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

        ZonedDateTime emision = ZonedDateTime.now(BOGOTA);
        String fecha = emision.format(DATE_FMT);
        String hora = emision.format(TIME_FMT);

        boolean esCredito = pagos.stream()
                .filter(p -> "CONFIRMADO".equalsIgnoreCase(p.getEstado()))
                .anyMatch(p -> "CREDITO_CLIENTE".equalsIgnoreCase(p.getMedioPago().getCodigo()));
        String paymentType = esCredito ? "2" : "1";
        String paymentCode = resolverCodigoMedioPago(pagos);

        LaFacturaCustomer customer = construirCliente(factura, config);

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

            List<LaFacturaTax> laFacturaTaxes = taxesLinea.isEmpty() ? null : taxesLinea.stream()
                    .map(t -> new LaFacturaTax(
                            mapearCodigoImpuestoDian(t.getCodigoImpuestoSnapshot()),
                            fmt(money(t.getValorImpuesto())),
                            fmt(t.getTarifaSnapshot() == null ? BigDecimal.ZERO : t.getTarifaSnapshot())))
                    .toList();

            String marca = linea.getProducto() != null && linea.getProducto().getMarca() != null
                    ? limpiar(linea.getProducto().getMarca().getDescripcion(), "Sin marca")
                    : "Sin marca";

            items.add(new LaFacturaItem(
                    fmt(qty),
                    fmt(unitPrice),
                    fmt(baseNeta),
                    limpiar(linea.getDescripcionSnapshot(), "Producto"),
                    marca,
                    "POS",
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

        String nota1 = limpiar(config.getNotaDefecto(), "Factura de venta " + factura.getConsecutivo());
        String nota2 = "Consecutivo POS: " + factura.getConsecutivo();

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

    private LaFacturaCustomer construirCliente(FacturaVenta factura, ConfiguracionFacturacionElectronica config) {
        Cliente cliente = factura.getCliente();
        String tipoDoc = cliente != null && cliente.getTipoDocumento() != null
                ? cliente.getTipoDocumento()
                : "CC";
        String dianDocType = mapearTipoDocumentoDian(tipoDoc);
        String additionalAccountId = "31".equals(dianDocType) ? "1" : "2";
        String numeroDoc = limpiar(
                cliente != null && cliente.getNumeroDocumento() != null
                        ? cliente.getNumeroDocumento()
                        : factura.getNumeroDocumentoCliente(),
                "222222222222");
        String nombre = limpiar(
                cliente != null && cliente.getNombre() != null
                        ? cliente.getNombre()
                        : factura.getNombreClienteSnapshot(),
                "Consumidor Final");
        String correo = cliente != null && cliente.getCorreo() != null && !cliente.getCorreo().isBlank()
                ? cliente.getCorreo().trim()
                : null;
        String direccion = cliente != null ? limpiar(cliente.getDireccion(), "Sin dirección") : "Sin dirección";
        String telefono = cliente != null ? limpiar(cliente.getTelefono(), "0000000") : "0000000";
        String ciudad = limpiar(config.getCiudadDefecto(), "Bogotá D.C.");
        String codigoMunicipio = limpiar(config.getCodigoMunicipioDefecto(), "11001");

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

    private String resolverCodigoMedioPago(List<VentaPago> pagos) {
        return pagos.stream()
                .filter(p -> "CONFIRMADO".equalsIgnoreCase(p.getEstado()))
                .findFirst()
                .map(p -> mapearCodigoMedioPagoDian(p.getMedioPago().getCodigo()))
                .orElse("10");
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
