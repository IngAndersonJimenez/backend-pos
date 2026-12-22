package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Medida;
import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPrecioHistorial;
import com.codevision.pos.domain.repository.catalogo.*;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoRequest;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoResponse;
import com.codevision.pos.domain.service.dto.producto.ProductoRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PrecioProductoServiceTest {

    @Mock private ProductoPrecioHistorialRepository precios;
    @Mock private ProductoRepository productos;
    @Mock private UsuarioRepository usuarios;

    @Mock private AgrupacionRepository agrupaciones;
    @Mock private MarcaService marcaService;
    @Mock private CategoriaService categoriaService;
    @Mock private MedidaService medidaService;
    @Mock private ImpuestoService impuestoService;
    @Mock private PrecioProductoService precioProductoServiceMock;
    @Mock private ProductoPresentacionService productoPresentacionService;
    @Mock private ProductoCodigoBarrasRepository codigosBarras;
    @Mock private ProductoImpuestoRepository productoImpuestos;
    @Mock private ProductoPresentacionRepository presentaciones;

    @Test
    void registrarHaceFlushDelCierreAntesDeInsertarNuevoPrecioVigente() {
        PrecioProductoService service = new PrecioProductoService(precios, productos, usuarios);

        Producto producto = new Producto();
        producto.setIdProducto(2L);

        ProductoPrecioHistorial anterior = new ProductoPrecioHistorial();
        anterior.setIdProductoPrecio(10L);
        anterior.setProducto(producto);
        anterior.setPrecioVenta(new BigDecimal("6250.0000"));
        anterior.setFechaInicio(LocalDateTime.now().minusDays(1));
        anterior.setFechaFin(null);

        when(productos.findById(2L)).thenReturn(Optional.of(producto));
        when(precios.findByProducto_IdProductoAndFechaFinIsNull(2L)).thenReturn(List.of(anterior));
        when(precios.findVigentes(eq(2L), any(LocalDateTime.class))).thenReturn(List.of(anterior));
        when(precios.save(any(ProductoPrecioHistorial.class))).thenAnswer(inv -> {
            ProductoPrecioHistorial saved = inv.getArgument(0);
            if (saved.getIdProductoPrecio() == null) {
                saved.setIdProductoPrecio(11L);
            }
            return saved;
        });

        PrecioProductoResponse res = service.registrar(
                2L,
                new PrecioProductoRequest(new BigDecimal("6500"), new BigDecimal("5000"), "Ajuste precio"),
                null);

        assertThat(res.id()).isEqualTo(11L);
        assertThat(anterior.getFechaFin()).isNotNull();

        InOrder order = inOrder(precios);
        order.verify(precios).save(anterior);
        order.verify(precios).flush();
        order.verify(precios).save(argThat(p -> p != anterior && p.getFechaFin() == null));
    }

    @Test
    void actualizarSoloNombreNoRegistraNuevoPrecioCuandoImporteEsIgualConDistintaEscala() {
        ProductoService productoService = new ProductoService(
                productos, agrupaciones, marcaService, categoriaService, medidaService, impuestoService,
                precioProductoServiceMock, productoPresentacionService, codigosBarras, productoImpuestos,
                precios, presentaciones);

        Medida medida = new Medida();
        medida.setIdMedida(1L);
        medida.setActivo(true);

        Producto existente = new Producto();
        existente.setIdProducto(2L);
        existente.setSku("SKU-2");
        existente.setDescripcion("Nombre anterior");
        existente.setMedidaInventario(medida);
        existente.setActivo(true);

        when(productos.findById(2L)).thenReturn(Optional.of(existente));
        when(productos.existsBySkuIgnoreCaseAndIdProductoNot("SKU-2", 2L)).thenReturn(false);
        when(medidaService.exigir(1L)).thenReturn(medida);
        when(productos.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(codigosBarras.findAllByProducto_IdProducto(2L)).thenReturn(List.of());
        when(productoImpuestos.findAllByIdProducto(2L)).thenReturn(List.of());
        when(productoPresentacionService.listarPorProducto(2L)).thenReturn(List.of());
        when(precioProductoServiceMock.precioVigente(eq(2L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(new PrecioProductoResponse(
                        10L, 2L, new BigDecimal("6250.0000"), new BigDecimal("5000.0000"),
                        LocalDateTime.now().minusDays(1), null, "Inicial", null)));

        ProductoRequest req = new ProductoRequest(
                "SKU-2", "Nombre actualizado", "Nombre actualizado",
                null, null, null, 1L, false, false, null, true,
                new BigDecimal("6250"), new BigDecimal("5000"), null,
                List.of(), List.of(), List.of());

        productoService.actualizar(2L, req, null);

        assertThat(existente.getDescripcion()).isEqualTo("Nombre actualizado");
        verify(precioProductoServiceMock, never()).registrar(anyLong(), any(), any());
    }
}
