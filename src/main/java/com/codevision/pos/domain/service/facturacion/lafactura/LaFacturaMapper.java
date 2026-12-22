package com.codevision.pos.domain.service.facturacion.lafactura;

import com.codevision.pos.domain.entity.facturacion.ConfiguracionFacturacionElectronica;
import com.codevision.pos.domain.entity.pagos.VentaPago;
import com.codevision.pos.domain.entity.terceros.Cliente;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.DetalleVentaImpuesto;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaPayloads.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class LaFacturaMapper {
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HHmmss");

    public LaFacturaRequest construirFactura(
            FacturaVenta factura,
            List<DetalleFacturaVenta> lineas,
            Map<Long, List<DetalleVentaImpuesto>> impuestosPorLinea,
            List<VentaPago> pagos,
            ConfiguracionFacturacionElectronica config,
            String prefijo,
            String numeroInterno) {
        return construirFactura(factura, lineas, impuestosPorLinea, pagos, config, prefijo, numeroInterno, Map.of());
    }

    public LaFacturaRequest construirFactura(
            FacturaVenta factura,
            List<DetalleFacturaVenta> lineas,
            Map<Long, List<DetalleVentaImpuesto>> impuestosPorLinea,
            List<VentaPago> pagos,
            ConfiguracionFacturacionElectronica config,
            String prefijo,
            String numeroInterno,
            Map<String, String> parametrosTp) {

        Map<String, String> tp = parametrosTp == null ? Map.of() : parametrosTp;
        ZonedDateTime emision = ZonedDateTime.now(BOGOTA);
        String fecha = emision.format(DATE_FMT);
        String hora = emision.format(TIME_FMT);

        boolean esCredito = pagos.stream()
                .filter(p -> "CONFIRMADO".equalsIgnoreCase(p.getEstado()))
                .anyMatch(p -> "CREDITO_CLIENTE".equalsIgnoreCase(p.getMedioPago().getCodigo()));
        String defaultPaymentType = param(tp, "lafactura.invoice.paymentType", "1");
        String paymentType = esCredito ? "2" : defaultPaymentType;
        String defaultPaymentCode = param(tp, "lafactura.invoice.paymentCode", "10");
        String paymentCode = resolverCodigoMedioPago(pagos, defaultPaymentCode);

        LaFacturaCustomer customer = construirCliente(factura, config, tp);

        String defaultBrand = param(tp, "lafactura.item.defaultBrand", "Genérica");
        String defaultModel = param(tp, "lafactura.item.defaultModel", "Estándar");

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal taxAmount = BigDecimal.ZERO;
        BigDecimal payAmount = BigDecimal.ZERO;
        List<LaFacturaItem> items = new ArrayList<>();

        for (DetalleFacturaVenta linea : lineas) {
            List<DetalleVentaImpuesto> taxesLinea = impuestosPorLinea.getOrDefault(linea.getIdDetalleVenta(), List.of());
            BigDecimal qty = linea.getCantidadBase().setScale(2, RoundingMode.HALF_UP);
            BigDecimal qtyExact = linea.getCantidadBase().signum() > 0 ? linea.getCantidadBase() : BigDecimal.ONE;
            BigDecimal descuentoLinea = money(linea.getDescuento());
            BigDecimal impuestoLinea = money(linea.getImpuestoTotal());
            BigDecimal totalLineaFinal = money(linea.getTotal());

            // Base neta antes de impuestos para que totalAmount - discountAmount + taxAmount == payAmount
            BigDecimal baseNeta = totalLineaFinal.subtract(impuestoLinea).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            BigDecimal brutoSinImpuesto = baseNeta.add(descuentoLinea).setScale(2, RoundingMode.HALF_UP);
            BigDecimal unitPrice = brutoSinImpuesto.divide(qtyExact, 2, RoundingMode.HALF_UP);

            List<LaFacturaAllowance> allowances = null;
            if (descuentoLinea.signum() > 0) {
                allowances = List.of(new LaFacturaAllowance(
                        "false",
                        "11",
                        "Descuento comercial",
                        fmt(brutoSinImpuesto),
                        fmt(descuentoLinea)));
            }

            List<LaFacturaTax> filtrados = taxesLinea.stream()
                    .filter(t -> !esImpuestoExcluido(t.getCodigoImpuestoSnapshot()))
                    .map(t -> new LaFacturaTax(
                            mapearCodigoImpuestoDian(t.getCodigoImpuestoSnapshot()),
                            fmt(money(t.getValorImpuesto())),
                            fmt(t.getTarifaSnapshot() == null ? BigDecimal.ZERO : t.getTarifaSnapshot())))
                    .toList();
            List<LaFacturaTax> laFacturaTaxes = filtrados.isEmpty() ? null : filtrados;

            String marca = linea.getProducto() != null && linea.getProducto().getMarca() != null
                    ? limpiar(linea.getProducto().getMarca().getDescripcion(), defaultBrand)
                    : defaultBrand;

            items.add(new LaFacturaItem(
                    fmt(qty),
                    fmt(unitPrice),
                    fmt(baseNeta),
                    limpiar(linea.getDescripcionSnapshot(), "Producto"),
                    marca,
                    defaultModel,
                    limpiar(linea.getSkuSnapshot(), "SKU"),
                    allowances,
                    laFacturaTaxes));

            totalAmount = totalAmount.add(brutoSinImpuesto);
            discountAmount = discountAmount.add(descuentoLinea);
            taxAmount = taxAmount.add(impuestoLinea);
            payAmount = payAmount.add(totalLineaFinal);
        }

        LaFacturaAmounts amounts = new LaFacturaAmounts(
                fmt(totalAmount),
                fmt(discountAmount),
                fmt(taxAmount),
                fmt(payAmount));

        String notaConfig = config != null ? config.getNotaDefecto() : null;
        String notaTp = param(tp, "lafactura.invoice.note2", null);
        String nota1 = limpiar(notaConfig != null ? notaConfig : notaTp, "Factura de venta " + factura.getConsecutivo());
        String nota2 = limpiar(notaTp, "Consecutivo POS: " + factura.getConsecutivo());

        LaFacturaInvoice invoice = new LaFacturaInvoice(
                prefijo,
                numeroInterno,
                fecha,
                hora,
                fecha,
                paymentType,
                paymentCode,
                nota1,
                nota2,
                customer,
                amounts,
                items);

        return new LaFacturaRequest(invoice);
    }

    private LaFacturaCustomer construirCliente(
            FacturaVenta factura,
            ConfiguracionFacturacionElectronica config,
            Map<String, String> tp) {
        Cliente cliente = factura.getCliente();
        String defaultDocType = param(tp, "lafactura.customer.documentType", "13");
        String tipoDoc = cliente != null && cliente.getTipoDocumento() != null && !cliente.getTipoDocumento().isBlank()
                ? cliente.getTipoDocumento()
                : defaultDocType;
        String dianDocType = mapearTipoDocumentoDian(tipoDoc);
        String defaultAccountId = param(tp, "lafactura.customer.additionalAccountID", "2");
        String additionalAccountId = "31".equals(dianDocType) ? "1" : defaultAccountId;
        String numeroDoc = limpiar(
                cliente != null && cliente.getNumeroDocumento() != null
                        ? cliente.getNumeroDocumento()
                        : factura.getNumeroDocumentoCliente(),
                param(tp, "lafactura.customer.documentNumber", "222222222222"));
        String nombre = limpiar(
                cliente != null && cliente.getNombre() != null
                        ? cliente.getNombre()
                        : factura.getNombreClienteSnapshot(),
                param(tp, "lafactura.customer.name", "Consumidor Final"));
        String correo = cliente != null && cliente.getCorreo() != null && !cliente.getCorreo().isBlank()
                ? cliente.getCorreo().trim()
                : param(tp, "lafactura.customer.email", null);
        String defaultAddress = param(tp, "lafactura.customer.addressLine", "Calle 1 # 1-1");
        String direccion = cliente != null ? limpiar(cliente.getDireccion(), defaultAddress) : defaultAddress;
        String defaultPhone = param(tp, "lafactura.customer.telephone", "00000000");
        String telefono = cliente != null ? limpiar(cliente.getTelefono(), defaultPhone) : defaultPhone;
        String ciudadConfig = config != null ? config.getCiudadDefecto() : null;
        String municipioConfig = config != null ? config.getCodigoMunicipioDefecto() : null;
        String ciudad = limpiar(ciudadConfig, param(tp, "lafactura.customer.city", "No Reporta"));
        String codigoMunicipio = limpiar(municipioConfig, param(tp, "lafactura.customer.countrySubentity", "11001"));

        return new LaFacturaCustomer(
                additionalAccountId,
                nombre,
                ciudad,
                codigoMunicipio,
                direccion,
                numeroDoc,
                dianDocType,
                telefono,
                correo);
    }

    public String mapearTipoDocumentoDian(String tipo) {
        if (tipo == null || tipo.isBlank()) return "13";
        return switch (tipo.trim().toUpperCase()) {
            case "RC", "11" -> "11";
            case "TI", "12" -> "12";
            case "CC", "13" -> "13";
            case "TE", "21" -> "21";
            case "CE", "22" -> "22";
            case "NIT", "31" -> "31";
            case "PAS", "PP", "41" -> "41";
            case "DIE", "42" -> "42";
            case "PPT", "47" -> "47";
            default -> "13";
        };
    }

    public String mapearCodigoMedioPagoDian(String codigoMedio) {
        if (codigoMedio == null || codigoMedio.isBlank()) return "10";
        return switch (codigoMedio.trim().toUpperCase()) {
            case "EFECTIVO" -> "10";
            case "TARJETA_CREDITO" -> "48";
            case "TARJETA_DEBITO" -> "49";
            case "TRANSFERENCIA" -> "42";
            case "QR" -> "47";
            case "CREDITO_CLIENTE" -> "30";
            default -> "10";
        };
    }

    public boolean esImpuestoExcluido(String codigoImpuesto) {
        if (codigoImpuesto == null || codigoImpuesto.isBlank()) return false;
        return codigoImpuesto.trim().toUpperCase().contains("EXCLUIDO");
    }

    public String mapearCodigoImpuestoDian(String codigoImpuesto) {
        if (codigoImpuesto == null || codigoImpuesto.isBlank()) return "01";
        String norm = codigoImpuesto.trim().toUpperCase();
        if (norm.startsWith("IVA") || norm.equals("01")) return "01";
        if (norm.startsWith("ICUI") || norm.equals("35")) return "35";
        if (norm.startsWith("IBUA") || norm.contains("AZUCAR") || norm.equals("34")) return "34";
        if (norm.startsWith("INC") || norm.startsWith("ICO") || norm.equals("04")) return "04";
        if (norm.contains("BOLSA") || norm.equals("22")) return "22";
        return "01";
    }

    private String resolverCodigoMedioPago(List<VentaPago> pagos, String fallbackCode) {
        return pagos.stream()
                .filter(p -> "CONFIRMADO".equalsIgnoreCase(p.getEstado()))
                .findFirst()
                .map(p -> mapearCodigoMedioPagoDian(p.getMedioPago().getCodigo()))
                .orElse(fallbackCode);
    }

    private String param(Map<String, String> tp, String key, String fallback) {
        if (tp == null) return fallback;
        String val = tp.get(key);
        return val == null || val.isBlank() ? fallback : val.trim();
    }

    private BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : value.setScale(2, RoundingMode.HALF_UP);
    }

    private String fmt(BigDecimal value) {
        return money(value).toPlainString();
    }

    private String limpiar(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
