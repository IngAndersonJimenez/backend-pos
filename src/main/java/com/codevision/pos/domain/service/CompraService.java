package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.*;
import com.codevision.pos.domain.entity.compras.*;
import com.codevision.pos.domain.entity.organizacion.*;
import com.codevision.pos.domain.entity.pagos.CuentaPorPagar;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.*;
import com.codevision.pos.domain.repository.compras.*;
import com.codevision.pos.domain.repository.organizacion.*;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.compra.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class CompraService {
    private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");
    private final FacturaCompraRepository facturas;
    private final DetalleFacturaCompraRepository detalles;
    private final DetalleCompraImpuestoRepository detalleImpuestos;
    private final ProductoRepository productos;
    private final ProductoPresentacionRepository presentaciones;
    private final ProductoImpuestoRepository productoImpuestos;
    private final EmpresaRepository empresas;
    private final SucursalRepository sucursales;
    private final BodegaRepository bodegas;
    private final ProveedorRepository proveedores;
    private final UsuarioRepository usuarios;
    private final CuentaPorPagarRepository cuentas;
    private final InventarioService inventarioService;
    private final CalculadorImpuestos calculadorImpuestos;

    public CompraService(FacturaCompraRepository facturas, DetalleFacturaCompraRepository detalles,
                         DetalleCompraImpuestoRepository detalleImpuestos, ProductoRepository productos,
                         ProductoPresentacionRepository presentaciones, ProductoImpuestoRepository productoImpuestos,
                         EmpresaRepository empresas, SucursalRepository sucursales, BodegaRepository bodegas,
                         ProveedorRepository proveedores, UsuarioRepository usuarios, CuentaPorPagarRepository cuentas,
                         InventarioService inventarioService,
                         CalculadorImpuestos calculadorImpuestos) {
        this.facturas = facturas; this.detalles = detalles; this.detalleImpuestos = detalleImpuestos;
        this.productos = productos; this.presentaciones = presentaciones; this.productoImpuestos = productoImpuestos;
        this.empresas = empresas; this.sucursales = sucursales; this.bodegas = bodegas; this.proveedores = proveedores;
        this.usuarios = usuarios; this.cuentas = cuentas; this.inventarioService = inventarioService;
        this.calculadorImpuestos = calculadorImpuestos;
    }

    public CompraResponse crearBorrador(CompraRequest request) {
        validar(request);
        Empresa empresa = empresa(request.empresaId());
        Sucursal sucursal = sucursal(request.sucursalId());
        Proveedor proveedor = proveedor(request.proveedorId());
        validarOrganizacion(empresa, sucursal, proveedor);
        String numeroFactura = request.numeroFactura().trim();
        if (facturas.existsByProveedor_IdProveedorAndNumeroFactura(proveedor.getIdProveedor(), numeroFactura))
            throw new IllegalArgumentException("Ya existe una factura con ese número para el proveedor");
        FacturaCompra factura = new FacturaCompra();
        factura.setEmpresa(empresa); factura.setSucursal(sucursal); factura.setProveedor(proveedor);
        factura.setNumeroFactura(numeroFactura); factura.setFechaEmision(request.fechaEmision());
        factura.setFechaEntrega(request.fechaEntrega()); factura.setFechaRegistro(LocalDateTime.now());
        factura.setObservacion(request.observacion()); factura.setEstado("BORRADOR");
        Usuario usuario = usuario(request.usuarioId()); validarUsuarioEmpresa(usuario, empresa);
        factura.setUsuario(usuario);
        inicializarTotales(factura);
        facturas.save(factura);
        reemplazarLineas(factura, request.lineas());
        return respuesta(factura);
    }

    public CompraResponse actualizarBorrador(Long id, CompraRequest request) {
        validar(request);
        FacturaCompra factura = facturas.findByIdForUpdate(id).orElseThrow(() -> new NoSuchElementException("No existe compra " + id));
        if (!"BORRADOR".equals(factura.getEstado())) throw new IllegalStateException("Solo se puede editar una compra en borrador");
        Empresa empresa = empresa(request.empresaId()); Sucursal sucursal = sucursal(request.sucursalId());
        Proveedor proveedor = proveedor(request.proveedorId()); validarOrganizacion(empresa, sucursal, proveedor);
        String numeroFactura = request.numeroFactura().trim();
        if (facturas.existsByProveedor_IdProveedorAndNumeroFacturaAndIdFacturaCompraNot(
                proveedor.getIdProveedor(), numeroFactura, id))
            throw new IllegalArgumentException("Ya existe una factura con ese número para el proveedor");
        detalleImpuestos.deleteAllByDetalleCompra_FacturaCompra_IdFacturaCompra(id);
        detalles.deleteAllByFacturaCompra_IdFacturaCompra(id);
        factura.setEmpresa(empresa); factura.setSucursal(sucursal); factura.setProveedor(proveedor);
        factura.setNumeroFactura(numeroFactura); factura.setFechaEmision(request.fechaEmision());
        factura.setFechaEntrega(request.fechaEntrega()); factura.setObservacion(request.observacion());
        Usuario usuario = usuario(request.usuarioId()); validarUsuarioEmpresa(usuario, empresa);
        factura.setUsuario(usuario); inicializarTotales(factura);
        reemplazarLineas(factura, request.lineas());
        return respuesta(factura);
    }

    public CompraResponse contabilizar(Long id, ContabilizarCompraRequest request) {
        FacturaCompra factura = facturas.findByIdForUpdate(id).orElseThrow(() -> new NoSuchElementException("No existe compra " + id));
        if (!"BORRADOR".equals(factura.getEstado())) throw new IllegalStateException("La compra ya fue procesada");
        if (request == null || request.bodegaId() == null) throw new IllegalArgumentException("La bodega de recepción es obligatoria");
        Bodega bodega = bodegas.findById(request.bodegaId()).orElseThrow(() -> new NoSuchElementException("No existe bodega " + request.bodegaId()));
        if (!Boolean.TRUE.equals(bodega.getActivo()) || !Objects.equals(bodega.getSucursal().getIdSucursal(), factura.getSucursal().getIdSucursal()))
            throw new IllegalArgumentException("La bodega debe estar activa y pertenecer a la sucursal de la compra");
        Usuario actor = usuario(request.usuarioId()); validarUsuarioEmpresa(actor, factura.getEmpresa());
        List<DetalleFacturaCompra> lineas = detalles.findAllByFacturaCompra_IdFacturaCompra(id);
        if (lineas.isEmpty()) throw new IllegalStateException("No se puede contabilizar una compra sin líneas");
        Map<Long, CompraLoteRequest> lotePorDetalle = new HashMap<>();
        if (request.lotes() != null) for (CompraLoteRequest lote : request.lotes()) {
            if (lote.detalleCompraId() == null || lotePorDetalle.put(lote.detalleCompraId(), lote) != null)
                throw new IllegalArgumentException("Cada detalle puede tener solo un lote en esta recepción");
        }
        Set<Long> idsLineas = lineas.stream().map(DetalleFacturaCompra::getIdDetalleCompra).collect(Collectors.toSet());
        if (!idsLineas.containsAll(lotePorDetalle.keySet())) throw new IllegalArgumentException("Se indicó un lote para un detalle que no pertenece a la compra");
        List<DetalleFacturaCompra> lineasOrdenadas = new ArrayList<>(lineas);
        lineasOrdenadas.sort(Comparator.comparing(d -> d.getProducto().getIdProducto()));
        for (DetalleFacturaCompra linea : lineasOrdenadas) {
            inventarioService.registrarEntradaCompra(linea, bodega, lotePorDetalle.get(linea.getIdDetalleCompra()), actor == null ? null : actor.getIdUsuario());
        }
        if (cuentas.existsByFacturaCompra_IdFacturaCompra(id)) throw new IllegalStateException("La compra ya tiene cuenta por pagar");
        CuentaPorPagar cuenta = new CuentaPorPagar();
        cuenta.setFacturaCompra(factura); cuenta.setFechaEmision(factura.getFechaEmision());
        cuenta.setFechaVencimiento(factura.getFechaEmision().plusDays(factura.getProveedor().getPlazoPagoDias()));
        cuenta.setValorOriginal(factura.getTotal()); cuenta.setSaldoPendiente(factura.getTotal());
        cuenta.setEstado(factura.getTotal().signum() == 0 ? "PAGADA" : "PENDIENTE");
        cuentas.save(cuenta);
        factura.setEstado("CONTABILIZADA");
        factura.setFechaEntrega(factura.getFechaEntrega() == null ? LocalDateTime.now() : factura.getFechaEntrega());
        return respuesta(factura);
    }

    public CompraResponse anular(Long id, Long usuarioId) {
        FacturaCompra factura = facturas.findByIdForUpdate(id).orElseThrow(() -> new NoSuchElementException("No existe compra " + id));
        validarUsuarioEmpresa(usuario(usuarioId), factura.getEmpresa());
        if (!"BORRADOR".equals(factura.getEstado()))
            throw new IllegalStateException("Una compra contabilizada debe revertirse mediante una devolución; no se anula directamente");
        factura.setEstado("ANULADA");
        return respuesta(factura);
    }

    @Transactional(readOnly = true)
    public Page<CompraResumenResponse> listar(Long sucursalId, Long proveedorId, String estado,
                                              String q, LocalDate desde, LocalDate hasta,
                                              Pageable pageable, Long usuarioId) {
        Usuario actor = usuario(usuarioId);
        if (actor == null) {
            throw new org.springframework.security.access.AccessDeniedException("Se requiere un usuario autenticado");
        }
        String estadoNorm = (estado == null || estado.isBlank()) ? null : estado.trim().toUpperCase();
        String queryNorm = (q == null || q.isBlank()) ? null : q.trim();
        return facturas.buscarPorEmpresa(
                actor.getEmpresa().getIdEmpresa(),
                sucursalId,
                proveedorId,
                estadoNorm,
                queryNorm,
                desde,
                hasta,
                pageable).map(this::resumen);
    }

    private CompraResumenResponse resumen(FacturaCompra f) {
        return new CompraResumenResponse(
                f.getIdFacturaCompra(),
                f.getNumeroFactura(),
                f.getEstado(),
                f.getProveedor().getIdProveedor(),
                f.getProveedor().getRazonSocial(),
                f.getProveedor().getNumeroDocumento(),
                f.getEmpresa().getIdEmpresa(),
                f.getSucursal().getIdSucursal(),
                f.getFechaEmision(),
                f.getFechaEntrega(),
                f.getFechaRegistro(),
                f.getSubtotal(),
                f.getDescuentoTotal(),
                f.getImpuestoTotal(),
                f.getTotal());
    }

    @Transactional(readOnly = true)
    public CompraResponse consultar(Long id, Long usuarioId) {
        FacturaCompra factura = facturas.findById(id).orElseThrow(() -> new NoSuchElementException("No existe compra " + id));
        validarUsuarioEmpresa(usuario(usuarioId), factura.getEmpresa());
        return respuesta(factura);
    }

    private void reemplazarLineas(FacturaCompra factura, List<CompraLineaRequest> requests) {
        BigDecimal subtotalTotal = ZERO_MONEY, descuentoTotal = ZERO_MONEY, impuestoTotal = ZERO_MONEY, total = ZERO_MONEY;
        for (CompraLineaRequest request : requests) {
            if (request == null || request.productoId() == null || request.cantidad() == null || request.cantidad().signum() <= 0
                    || request.costoUnitarioPresentacion() == null || request.costoUnitarioPresentacion().signum() < 0)
                throw new IllegalArgumentException("Cada línea requiere producto, cantidad y costo válidos");
            Producto producto = productos.findById(request.productoId()).orElseThrow(() -> new NoSuchElementException("No existe producto " + request.productoId()));
            if (!Boolean.TRUE.equals(producto.getActivo())) throw new IllegalArgumentException("Producto inactivo: " + producto.getSku());
            if (Boolean.TRUE.equals(producto.getEsCompuesto())) throw new IllegalArgumentException("No se pueden registrar compras directas sobre productos compuestos: " + producto.getSku());
            ProductoPresentacion presentacion = null;
            BigDecimal factor = BigDecimal.ONE;
            if (request.presentacionId() != null) {
                presentacion = presentaciones.findByIdPresentacionAndProducto_IdProducto(request.presentacionId(), producto.getIdProducto())
                        .orElseThrow(() -> new IllegalArgumentException("La presentación no pertenece al producto"));
                if (!Boolean.TRUE.equals(presentacion.getActivo()) || !Boolean.TRUE.equals(presentacion.getPermiteCompra())) throw new IllegalArgumentException("La presentación no está habilitada para compra");
                factor = presentacion.getFactorABase();
            }
            BigDecimal cantidad = request.cantidad().setScale(3, RoundingMode.HALF_UP);
            BigDecimal cantidadBase = cantidad.multiply(factor).setScale(3, RoundingMode.HALF_UP);
            if (cantidad.signum() <= 0 || cantidadBase.signum() <= 0 || (!Boolean.TRUE.equals(producto.getPermiteFraccion()) && cantidadBase.stripTrailingZeros().scale() > 0))
                throw new IllegalArgumentException("Cantidad base inválida para " + producto.getSku());
            BigDecimal bruto = cantidad.multiply(request.costoUnitarioPresentacion()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal descuento = dinero(request.descuento());
            if (descuento.signum() < 0) throw new IllegalArgumentException("El descuento no puede ser negativo");
            if (descuento.compareTo(bruto) > 0) throw new IllegalArgumentException("El descuento supera el valor de la línea");
            BigDecimal base = bruto.subtract(descuento);
            CalculadorImpuestos.Resultado taxes = calculadorImpuestos.calcular(base, cantidadBase,
                    productoImpuestos.findAllByIdProductoAndActivoTrue(producto.getIdProducto()));

            DetalleFacturaCompra linea = new DetalleFacturaCompra(); linea.setFacturaCompra(factura); linea.setProducto(producto);
            linea.setPresentacion(presentacion); linea.setSkuSnapshot(producto.getSku()); linea.setDescripcionSnapshot(producto.getDescripcion());
            linea.setCantidadPresentacion(cantidad); linea.setFactorABase(factor); linea.setCantidadBase(cantidadBase);
            linea.setCostoUnitarioBase(base.divide(cantidadBase, 4, RoundingMode.HALF_UP));
            linea.setDescuento(descuento); linea.setSubtotal(bruto); linea.setImpuestoTotal(taxes.valorTotal());
            linea.setTotal(base.add(taxes.valorIncremental()).setScale(2, RoundingMode.HALF_UP));
            detalles.save(linea);
            for (CalculadorImpuestos.ImpuestoCalculado tax : taxes.impuestos()) {
                DetalleCompraImpuesto snapshot = new DetalleCompraImpuesto(); snapshot.setDetalleCompra(linea); snapshot.setImpuesto(tax.impuesto());
                snapshot.setCodigoImpuestoSnapshot(tax.impuesto().getCodigo()); snapshot.setTarifaSnapshot(tax.tasa());
                snapshot.setBaseGravable(tax.base()); snapshot.setValorImpuesto(tax.valor()); detalleImpuestos.save(snapshot);
            }
            subtotalTotal = subtotalTotal.add(bruto); descuentoTotal = descuentoTotal.add(descuento);
            impuestoTotal = impuestoTotal.add(taxes.valorTotal()); total = total.add(linea.getTotal());
        }
        factura.setSubtotal(subtotalTotal.setScale(2, RoundingMode.HALF_UP)); factura.setDescuentoTotal(descuentoTotal.setScale(2, RoundingMode.HALF_UP));
        factura.setImpuestoTotal(impuestoTotal.setScale(2, RoundingMode.HALF_UP)); factura.setTotal(total.setScale(2, RoundingMode.HALF_UP));
    }

    private void validar(CompraRequest r) {
        if (r == null || r.empresaId() == null || r.sucursalId() == null || r.proveedorId() == null || r.fechaEmision() == null
                || r.numeroFactura() == null || r.numeroFactura().isBlank() || r.numeroFactura().length() > 80)
            throw new IllegalArgumentException("Empresa, sucursal, proveedor, fecha y número de factura son obligatorios");
        if (r.lineas() == null || r.lineas().isEmpty()) throw new IllegalArgumentException("La compra debe tener al menos una línea");
    }
    private void validarOrganizacion(Empresa e, Sucursal s, Proveedor p) {
        if (!Boolean.TRUE.equals(e.getActivo()) || !Boolean.TRUE.equals(s.getActivo()) || !Boolean.TRUE.equals(p.getActivo())) throw new IllegalArgumentException("Empresa, sucursal y proveedor deben estar activos");
        if (!Objects.equals(s.getEmpresa().getIdEmpresa(), e.getIdEmpresa())) throw new IllegalArgumentException("La sucursal debe pertenecer a la empresa indicada");
    }
    private void validarUsuarioEmpresa(Usuario usuario, Empresa empresa) {
        if (usuario != null && (!Boolean.TRUE.equals(usuario.getActivo()) || !Objects.equals(usuario.getEmpresa().getIdEmpresa(), empresa.getIdEmpresa())))
            throw new IllegalArgumentException("El usuario debe estar activo y pertenecer a la empresa");
    }
    private void inicializarTotales(FacturaCompra f) { f.setSubtotal(ZERO_MONEY); f.setDescuentoTotal(ZERO_MONEY); f.setImpuestoTotal(ZERO_MONEY); f.setTotal(ZERO_MONEY); }
    private BigDecimal dinero(BigDecimal v) { return v == null ? ZERO_MONEY : v.setScale(2, RoundingMode.HALF_UP); }
    private Empresa empresa(Long id) { return empresas.findById(id).orElseThrow(() -> new NoSuchElementException("No existe empresa " + id)); }
    private Sucursal sucursal(Long id) { return sucursales.findById(id).orElseThrow(() -> new NoSuchElementException("No existe sucursal " + id)); }
    private Proveedor proveedor(Long id) { return proveedores.findById(id).orElseThrow(() -> new NoSuchElementException("No existe proveedor " + id)); }
    private Usuario usuario(Long id) { return id == null ? null : usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id)); }

    private CompraResponse respuesta(FacturaCompra f) {
        List<CompraLineaResponse> lineas = detalles.findAllByFacturaCompra_IdFacturaCompra(f.getIdFacturaCompra()).stream().map(d ->
                new CompraLineaResponse(d.getIdDetalleCompra(), d.getProducto().getIdProducto(), d.getSkuSnapshot(), d.getDescripcionSnapshot(),
                        Boolean.TRUE.equals(d.getProducto().getControlaVencimiento()),
                        d.getCantidadPresentacion(), d.getCantidadBase(), d.getCostoUnitarioBase(), d.getSubtotal(), d.getDescuento(), d.getImpuestoTotal(), d.getTotal())).toList();
        return new CompraResponse(f.getIdFacturaCompra(), f.getNumeroFactura(), f.getEstado(), f.getProveedor().getIdProveedor(),
                f.getEmpresa().getIdEmpresa(), f.getSucursal().getIdSucursal(), f.getFechaEmision(), f.getSubtotal(),
                f.getDescuentoTotal(), f.getImpuestoTotal(), f.getTotal(), lineas);
    }
}
