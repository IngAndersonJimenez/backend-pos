package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoComponente;
import com.codevision.pos.domain.entity.inventario.EnsambleCompuesto;
import com.codevision.pos.domain.entity.inventario.Inventario;
import com.codevision.pos.domain.entity.inventario.InventarioLote;
import com.codevision.pos.domain.entity.inventario.MovimientoInventario;
import com.codevision.pos.domain.entity.inventario.TipoMovimientoInventario;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.catalogo.ProductoComponenteRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.inventario.EnsambleCompuestoRepository;
import com.codevision.pos.domain.repository.inventario.InventarioLoteRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.inventario.MovimientoInventarioRepository;
import com.codevision.pos.domain.repository.inventario.TipoMovimientoInventarioRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.inventario.DisponibilidadCompuestoResponse;
import com.codevision.pos.domain.service.dto.inventario.EnsambleCompuestoResponse;
import com.codevision.pos.domain.service.dto.inventario.OperacionCompuestoRequest;
import com.codevision.pos.domain.service.dto.producto.CrearProductoCompuestoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoComponenteRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoComponenteResponse;
import com.codevision.pos.domain.service.dto.producto.ProductoResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductoCompuestoServiceTest {

    @Mock private ProductoService productoService;
    @Mock private ProductoRepository productos;
    @Mock private ProductoComponenteRepository componentesRepo;
    @Mock private InventarioRepository inventarios;
    @Mock private InventarioLoteRepository lotes;
    @Mock private MovimientoInventarioRepository movimientos;
    @Mock private TipoMovimientoInventarioRepository tipos;
    @Mock private EnsambleCompuestoRepository ensambles;
    @Mock private BodegaRepository bodegas;
    @Mock private UsuarioRepository usuarios;

    private ProductoCompuestoService service;

    private Empresa empresa;
    private Bodega bodega;
    private Usuario usuario;
    private Producto vino;
    private Producto galletas;
    private Producto ancheta;

    @BeforeEach
    void setUp() {
        service = new ProductoCompuestoService(
                productoService, productos, componentesRepo, inventarios,
                lotes, movimientos, tipos, ensambles, bodegas, usuarios);

        empresa = new Empresa();
        empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal();
        sucursal.setIdSucursal(2L);
        sucursal.setEmpresa(empresa);
        bodega = new Bodega();
        bodega.setIdBodega(3L);
        bodega.setCodigo("BD001");
        bodega.setSucursal(sucursal);
        bodega.setActivo(true);

        usuario = new Usuario();
        usuario.setIdUsuario(1L);
        usuario.setEmpresa(empresa);
        usuario.setActivo(true);

        vino = new Producto();
        vino.setIdProducto(1015L);
        vino.setSku("1015");
        vino.setDescripcion("Vino de uva");
        vino.setActivo(true);
        vino.setEsCompuesto(false);
        vino.setPermiteFraccion(false);
        vino.setControlaVencimiento(false);

        galletas = new Producto();
        galletas.setIdProducto(1016L);
        galletas.setSku("1016");
        galletas.setDescripcion("Galletas Caravana");
        galletas.setActivo(true);
        galletas.setEsCompuesto(false);
        galletas.setPermiteFraccion(false);
        galletas.setControlaVencimiento(false);

        ancheta = new Producto();
        ancheta.setIdProducto(1017L);
        ancheta.setSku("1017");
        ancheta.setDescripcion("Ancheta 1");
        ancheta.setActivo(true);
        ancheta.setEsCompuesto(true);
        ancheta.setPermiteFraccion(false);
        ancheta.setControlaVencimiento(false);
    }

    @Test
    void crearCompuestoReserva8VinosY8GalletasDejando2GalletasLibresYCostoCompuestoEnCero() {
        Inventario invVino = inventario(vino, "8.000", "0.000", "20000.0000");
        Inventario invGalletas = inventario(galletas, "10.000", "0.000", "8000.0000");
        Inventario invAncheta = inventario(ancheta, "0.000", "0.000", "0.0000");

        when(bodegas.findById(3L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(productos.findById(1015L)).thenReturn(Optional.of(vino));
        when(productos.findById(1016L)).thenReturn(Optional.of(galletas));
        when(productos.findById(1017L)).thenReturn(Optional.of(ancheta));

        ProductoResponse baseResp = new ProductoResponse(
                1017L, "1017", "Ancheta 1", "Ancheta 1",
                null, null, null, 1L, false, false, null, true,
                new BigDecimal("45000.00"), List.of(), List.of(), List.of(), true, List.of());
        when(productoService.crear(any(), eq(1L))).thenReturn(baseResp);
        when(productos.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(componentesRepo.save(any(ProductoComponente.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductoComponente pcVino = componente(ancheta, vino, "1.000");
        ProductoComponente pcGalletas = componente(ancheta, galletas, "1.000");
        when(componentesRepo.findAllActivosPorPadre(1017L))
                .thenReturn(List.of(pcVino, pcGalletas));

        when(inventarios.findForUpdate(1015L, 3L)).thenReturn(Optional.of(invVino));
        when(inventarios.findForUpdate(1016L, 3L)).thenReturn(Optional.of(invGalletas));
        when(inventarios.findForUpdate(1017L, 3L)).thenReturn(Optional.of(invAncheta));

        TipoMovimientoInventario tipoReserva = tipo("RESERVA_COMPUESTO");
        TipoMovimientoInventario tipoArmado = tipo("ARMADO_ENTRADA");
        when(tipos.findByCodigoAndActivoTrue("RESERVA_COMPUESTO")).thenReturn(Optional.of(tipoReserva));
        when(tipos.findByCodigoAndActivoTrue("ARMADO_ENTRADA")).thenReturn(Optional.of(tipoArmado));
        when(ensambles.save(any(EnsambleCompuesto.class))).thenAnswer(inv -> {
            EnsambleCompuesto e = inv.getArgument(0);
            e.setIdEnsamble(100L);
            return e;
        });

        ProductoResponse enrichedResp = new ProductoResponse(
                1017L, "1017", "Ancheta 1", "Ancheta 1",
                null, null, null, 1L, false, false, null, true,
                new BigDecimal("45000.00"), List.of(), List.of(), List.of(), true,
                List.of(
                        new ProductoComponenteResponse(1015L, "1015", "Vino de uva", new BigDecimal("1.000")),
                        new ProductoComponenteResponse(1016L, "1016", "Galletas Caravana", new BigDecimal("1.000"))));
        when(productoService.buscarPorId(1017L)).thenReturn(enrichedResp);

        CrearProductoCompuestoRequest request = new CrearProductoCompuestoRequest(
                "1017", "Ancheta 1", "Ancheta 1",
                null, null, null, 1L, new BigDecimal("45000.00"), "Precio lanzamiento",
                3L, new BigDecimal("8"), "Armado inicial",
                List.of(), List.of(),
                List.of(
                        new ProductoComponenteRequest(1015L, BigDecimal.ONE),
                        new ProductoComponenteRequest(1016L, BigDecimal.ONE)));

        ProductoResponse result = service.crearCompuesto(request, 1L);

        assertThat(result.esCompuesto()).isTrue();
        assertThat(result.componentes()).hasSize(2);
        // 8 vinos reservados, 0 libres
        assertThat(invVino.getUnidadesDisponibles()).isEqualByComparingTo("0.000");
        assertThat(invVino.getUnidadesReservadas()).isEqualByComparingTo("8.000");
        // 8 galletas reservadas, 2 libres
        assertThat(invGalletas.getUnidadesDisponibles()).isEqualByComparingTo("2.000");
        assertThat(invGalletas.getUnidadesReservadas()).isEqualByComparingTo("8.000");
        // 8 anchetas armadas con costo promedio 0.0000 (sin doble valorización)
        assertThat(invAncheta.getUnidadesDisponibles()).isEqualByComparingTo("8.000");
        assertThat(invAncheta.getCostoPromedio()).isEqualByComparingTo("0.0000");

        verify(movimientos, times(3)).save(any(MovimientoInventario.class));
        ArgumentCaptor<EnsambleCompuesto> ensambleCaptor = ArgumentCaptor.forClass(EnsambleCompuesto.class);
        verify(ensambles).save(ensambleCaptor.capture());
        assertThat(ensambleCaptor.getValue().getTipoOperacion()).isEqualTo("ARMADO");
        assertThat(ensambleCaptor.getValue().getCantidad()).isEqualByComparingTo("8.000");
    }

    @Test
    void armarRechazaSiSuperaMaximoArmableDeComponentes() {
        Inventario invVino = inventario(vino, "8.000", "0.000", "20000.0000");
        Inventario invGalletas = inventario(galletas, "10.000", "0.000", "8000.0000");
        Inventario invAncheta = inventario(ancheta, "0.000", "0.000", "0.0000");

        when(bodegas.findById(3L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(productos.findById(1017L)).thenReturn(Optional.of(ancheta));
        when(componentesRepo.findAllActivosPorPadre(1017L))
                .thenReturn(List.of(componente(ancheta, vino, "1.000"), componente(ancheta, galletas, "1.000")));
        when(inventarios.findForUpdate(1015L, 3L)).thenReturn(Optional.of(invVino));
        when(inventarios.findForUpdate(1016L, 3L)).thenReturn(Optional.of(invGalletas));
        when(inventarios.findForUpdate(1017L, 3L)).thenReturn(Optional.of(invAncheta));

        assertThatThrownBy(() -> service.armar(1017L, new OperacionCompuestoRequest(3L, new BigDecimal("9"), null), 1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("1015");

        verify(ensambles, never()).save(any());
    }

    @Test
    void crearCompuestoRechazaAnidamientoDeCompuestos() {
        Producto otroCompuesto = new Producto();
        otroCompuesto.setIdProducto(2000L);
        otroCompuesto.setSku("2000");
        otroCompuesto.setActivo(true);
        otroCompuesto.setEsCompuesto(true);

        when(productos.findById(2000L)).thenReturn(Optional.of(otroCompuesto));

        CrearProductoCompuestoRequest request = new CrearProductoCompuestoRequest(
                "2001", "Mega Ancheta", null,
                null, null, null, 1L, new BigDecimal("90000"), null,
                3L, BigDecimal.ONE, null,
                List.of(), List.of(),
                List.of(new ProductoComponenteRequest(2000L, BigDecimal.ONE)));

        assertThatThrownBy(() -> service.crearCompuesto(request, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("anidar productos compuestos");
    }

    @Test
    void descomponerLiberaComponentesYLotesReservados() {
        vino.setControlaVencimiento(true);
        Inventario invVino = inventario(vino, "0.000", "8.000", "20000.0000");
        Inventario invGalletas = inventario(galletas, "2.000", "8.000", "8000.0000");
        Inventario invAncheta = inventario(ancheta, "8.000", "0.000", "0.0000");

        InventarioLote loteVino = new InventarioLote();
        loteVino.setIdLote(55L);
        loteVino.setProducto(vino);
        loteVino.setBodega(bodega);
        loteVino.setNumeroLote("LOTE-V1");
        loteVino.setFechaVencimiento(LocalDate.now().plusDays(90));
        loteVino.setCantidadInicial(new BigDecimal("8.000"));
        loteVino.setCantidadDisponible(new BigDecimal("0.000"));
        loteVino.setCantidadReservada(new BigDecimal("8.000"));

        when(bodegas.findById(3L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(productos.findById(1017L)).thenReturn(Optional.of(ancheta));
        when(componentesRepo.findAllActivosPorPadre(1017L))
                .thenReturn(List.of(componente(ancheta, vino, "1.000"), componente(ancheta, galletas, "1.000")));
        when(inventarios.findForUpdate(1015L, 3L)).thenReturn(Optional.of(invVino));
        when(inventarios.findForUpdate(1016L, 3L)).thenReturn(Optional.of(invGalletas));
        when(inventarios.findForUpdate(1017L, 3L)).thenReturn(Optional.of(invAncheta));
        when(lotes.findReservedForReleaseForUpdate(1015L, 3L)).thenReturn(List.of(loteVino));
        when(tipos.findByCodigoAndActivoTrue("LIBERACION_COMPUESTO")).thenReturn(Optional.of(tipo("LIBERACION_COMPUESTO")));
        when(tipos.findByCodigoAndActivoTrue("DESARMADO_SALIDA")).thenReturn(Optional.of(tipo("DESARMADO_SALIDA")));
        when(ensambles.save(any(EnsambleCompuesto.class))).thenAnswer(inv -> {
            EnsambleCompuesto e = inv.getArgument(0);
            e.setIdEnsamble(101L);
            return e;
        });

        EnsambleCompuestoResponse res = service.descomponer(
                1017L, new OperacionCompuestoRequest(3L, new BigDecimal("3"), "Liberar para venta suelta"), 1L);

        assertThat(res.tipoOperacion()).isEqualTo("DESCOMPOSICION");
        assertThat(res.cantidad()).isEqualByComparingTo("3.000");
        assertThat(res.unidadesArmadasResultantes()).isEqualByComparingTo("5.000");

        assertThat(invAncheta.getUnidadesDisponibles()).isEqualByComparingTo("5.000");
        assertThat(invVino.getUnidadesDisponibles()).isEqualByComparingTo("3.000");
        assertThat(invVino.getUnidadesReservadas()).isEqualByComparingTo("5.000");
        assertThat(invGalletas.getUnidadesDisponibles()).isEqualByComparingTo("5.000");
        assertThat(invGalletas.getUnidadesReservadas()).isEqualByComparingTo("5.000");
        assertThat(loteVino.getCantidadDisponible()).isEqualByComparingTo("3.000");
        assertThat(loteVino.getCantidadReservada()).isEqualByComparingTo("5.000");
    }

    @Test
    void consultarDisponibilidadCalculaMaximoAdicionalYCostoReferencia() {
        Inventario invVino = inventario(vino, "4.000", "8.000", "20000.0000");
        Inventario invGalletas = inventario(galletas, "10.000", "8.000", "8000.0000");
        Inventario invAncheta = inventario(ancheta, "8.000", "0.000", "0.0000");

        when(bodegas.findById(3L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(productos.findById(1017L)).thenReturn(Optional.of(ancheta));
        when(componentesRepo.findAllActivosPorPadre(1017L))
                .thenReturn(List.of(componente(ancheta, vino, "1.000"), componente(ancheta, galletas, "2.000")));
        when(inventarios.findByProducto_IdProductoAndBodega_IdBodega(1017L, 3L)).thenReturn(Optional.of(invAncheta));
        when(inventarios.findByProducto_IdProductoAndBodega_IdBodega(1015L, 3L)).thenReturn(Optional.of(invVino));
        when(inventarios.findByProducto_IdProductoAndBodega_IdBodega(1016L, 3L)).thenReturn(Optional.of(invGalletas));

        DisponibilidadCompuestoResponse resp = service.consultarDisponibilidad(1017L, 3L, 1L);

        assertThat(resp.unidadesArmadas()).isEqualByComparingTo("8.000");
        // vino: floor(4/1) = 4, galletas: floor(10/2) = 5 -> min = 4
        assertThat(resp.maximoAdicionalArmable()).isEqualByComparingTo("4.000");
        // costo ref: 1*20000 + 2*8000 = 36000
        assertThat(resp.costoReferenciaUnitario()).isEqualByComparingTo("36000.0000");
        assertThat(resp.componentes()).hasSize(2);
    }

    private Inventario inventario(Producto p, String disponible, String reservado, String costo) {
        Inventario inv = new Inventario();
        inv.setProducto(p);
        inv.setBodega(bodega);
        inv.setUnidadesDisponibles(new BigDecimal(disponible));
        inv.setUnidadesReservadas(new BigDecimal(reservado));
        inv.setCostoPromedio(new BigDecimal(costo));
        return inv;
    }

    private ProductoComponente componente(Producto padre, Producto hijo, String cantidad) {
        ProductoComponente pc = new ProductoComponente();
        pc.setProductoPadre(padre);
        pc.setProductoHijo(hijo);
        pc.setCantidad(new BigDecimal(cantidad));
        return pc;
    }

    private TipoMovimientoInventario tipo(String codigo) {
        TipoMovimientoInventario t = new TipoMovimientoInventario();
        t.setCodigo(codigo);
        t.setActivo(true);
        return t;
    }
}
