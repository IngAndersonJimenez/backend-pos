package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.compras.DetalleOrdenCompra;
import com.codevision.pos.domain.entity.compras.FacturaCompra;
import com.codevision.pos.domain.entity.compras.OrdenCompra;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.compras.DetalleOrdenCompraRepository;
import com.codevision.pos.domain.repository.compras.FacturaCompraRepository;
import com.codevision.pos.domain.repository.compras.OrdenCompraRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.CompraService;
import com.codevision.pos.domain.service.dto.compra.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrdenCompraServiceTest {

    @Mock private OrdenCompraRepository ordenCompraRepository;
    @Mock private DetalleOrdenCompraRepository detalleRepository;
    @Mock private BodegaRepository bodegaRepository;
    @Mock private ProveedorRepository proveedorRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private ProductoPresentacionRepository presentacionRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private FacturaCompraRepository facturaCompraRepository;
    @Mock private CompraService compraService;

    private OrdenCompraService service;
    private Usuario actor;
    private Empresa empresa;
    private Sucursal sucursal;
    private Bodega bodega;
    private Proveedor proveedor;
    private Producto producto;

    @BeforeEach
    void setUp() {
        service = new OrdenCompraService(
                ordenCompraRepository,
                detalleRepository,
                bodegaRepository,
                proveedorRepository,
                productoRepository,
                presentacionRepository,
                usuarioRepository,
                facturaCompraRepository,
                compraService
        );

        empresa = new Empresa();
        empresa.setIdEmpresa(1L);

        sucursal = new Sucursal();
        sucursal.setIdSucursal(10L);
        sucursal.setEmpresa(empresa);

        bodega = new Bodega();
        bodega.setIdBodega(100L);
        bodega.setNombre("Bodega Principal");
        bodega.setSucursal(sucursal);

        actor = new Usuario();
        actor.setIdUsuario(5L);
        actor.setEmpresa(empresa);

        proveedor = new Proveedor();
        proveedor.setIdProveedor(20L);
        proveedor.setRazonSocial("Distribuidora Central");

        producto = new Producto();
        producto.setIdProducto(1L);
        producto.setSku("SKU-1");
        producto.setDescripcion("Leche Entera");
        producto.setEsCompuesto(false);
    }

    @Test
    void crearOrdenCalculaTotalesYEstadoBorrador() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));
        when(proveedorRepository.findById(20L)).thenReturn(Optional.of(proveedor));
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto));
        when(ordenCompraRepository.save(any(OrdenCompra.class))).thenAnswer(inv -> {
            OrdenCompra oc = inv.getArgument(0);
            oc.setIdOrdenCompra(50L);
            return oc;
        });

        OrdenCompraResponse resp = service.crear(new OrdenCompraRequest(
                100L, 20L, LocalDate.now().plusDays(3), "Pedido semanal",
                List.of(new OrdenCompraRequest.Linea(1L, null, new BigDecimal("10"), new BigDecimal("3500"), true))
        ), 5L);

        assertThat(resp.id()).isEqualTo(50L);
        assertThat(resp.estado()).isEqualTo("BORRADOR");
        assertThat(resp.total()).isEqualByComparingTo("35000.00");
        assertThat(resp.lineas()).hasSize(1);
        assertThat(resp.lineas().get(0).origenSugerido()).isTrue();
    }

    @Test
    void recepcionParcialYTotalActualizanEstadoYValidanLimite() {
        OrdenCompra oc = new OrdenCompra();
        oc.setIdOrdenCompra(50L);
        oc.setEmpresa(empresa);
        oc.setSucursal(sucursal);
        oc.setBodega(bodega);
        oc.setProveedor(proveedor);
        oc.setNumeroOrden("OC-001");
        oc.setEstado("ENVIADA");
        oc.setSubtotal(new BigDecimal("35000.00"));
        oc.setTotal(new BigDecimal("35000.00"));

        DetalleOrdenCompra det = new DetalleOrdenCompra();
        det.setIdDetalleOrdenCompra(1L);
        det.setOrdenCompra(oc);
        det.setProducto(producto);
        det.setFactorABase(new BigDecimal("1.000000"));
        det.setCantidadOrdenada(new BigDecimal("10.000"));
        det.setCantidadRecibida(new BigDecimal("0.000"));
        det.setCostoUnitarioEstimado(new BigDecimal("3500.0000"));
        det.setSubtotal(new BigDecimal("35000.00"));

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(ordenCompraRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(oc));
        when(detalleRepository.findAllByOrdenCompraId(50L)).thenReturn(List.of(det));

        // Recepción parcial de 4 unidades
        OrdenCompraResponse parcial = service.registrarRecepcion(50L,
                new RegistrarRecepcionOrdenRequest(List.of(
                        new RegistrarRecepcionOrdenRequest.LineaRecepcion(1L, new BigDecimal("4"))
                )), 5L);
        assertThat(parcial.estado()).isEqualTo("RECIBIDA_PARCIAL");
        assertThat(parcial.lineas().get(0).cantidadPendiente()).isEqualByComparingTo("6.000");

        // Sobre-recepción rechazada
        assertThatThrownBy(() -> service.registrarRecepcion(50L,
                new RegistrarRecepcionOrdenRequest(List.of(
                        new RegistrarRecepcionOrdenRequest.LineaRecepcion(1L, new BigDecimal("7"))
                )), 5L))
                .isInstanceOf(IllegalArgumentException.class);

        // Recepción restante de 6 unidades -> RECIBIDA_TOTAL
        OrdenCompraResponse total = service.registrarRecepcion(50L,
                new RegistrarRecepcionOrdenRequest(List.of(
                        new RegistrarRecepcionOrdenRequest.LineaRecepcion(1L, new BigDecimal("6"))
                )), 5L);
        assertThat(total.estado()).isEqualTo("RECIBIDA_TOTAL");
        assertThat(total.lineas().get(0).cantidadPendiente()).isEqualByComparingTo("0.000");
    }

    @Test
    void generarBorradorCompraEnlazaOrdenCompra() {
        OrdenCompra oc = new OrdenCompra();
        oc.setIdOrdenCompra(50L);
        oc.setEmpresa(empresa);
        oc.setSucursal(sucursal);
        oc.setBodega(bodega);
        oc.setProveedor(proveedor);
        oc.setNumeroOrden("OC-001");
        oc.setEstado("APROBADA");

        DetalleOrdenCompra det = new DetalleOrdenCompra();
        det.setIdDetalleOrdenCompra(1L);
        det.setOrdenCompra(oc);
        det.setProducto(producto);
        det.setFactorABase(BigDecimal.ONE);
        det.setCantidadOrdenada(new BigDecimal("10.000"));
        det.setCantidadRecibida(BigDecimal.ZERO);
        det.setCostoUnitarioEstimado(new BigDecimal("3500.0000"));
        det.setSubtotal(new BigDecimal("35000.00"));

        CompraResponse borradorMock = mock(CompraResponse.class);
        when(borradorMock.id()).thenReturn(77L);
        FacturaCompra fc = new FacturaCompra();

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(ordenCompraRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(oc));
        when(detalleRepository.findAllByOrdenCompraId(50L)).thenReturn(List.of(det));
        when(compraService.crearBorrador(any())).thenReturn(borradorMock);
        when(facturaCompraRepository.findById(77L)).thenReturn(Optional.of(fc));

        CompraResponse result = service.generarBorradorCompra(50L, 5L);

        assertThat(result.id()).isEqualTo(77L);
        assertThat(fc.getOrdenCompra()).isSameAs(oc);
        verify(facturaCompraRepository).save(fc);
    }
}
