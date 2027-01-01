package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Medida;
import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoCodigoBarras;
import com.codevision.pos.domain.entity.catalogo.ProductoImpuesto;
import com.codevision.pos.domain.entity.catalogo.ProductoPrecioHistorial;
import com.codevision.pos.domain.repository.catalogo.AgrupacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoCodigoBarrasRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoImpuestoRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoPrecioHistorialRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.service.dto.producto.CodigoBarrasRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock private ProductoRepository productos;
    @Mock private AgrupacionRepository agrupaciones;
    @Mock private MarcaService marcaService;
    @Mock private CategoriaService categoriaService;
    @Mock private MedidaService medidaService;
    @Mock private ImpuestoService impuestoService;
    @Mock private PrecioProductoService precioProductoService;
    @Mock private ProductoPresentacionService productoPresentacionService;
    @Mock private ProductoCodigoBarrasRepository codigosBarras;
    @Mock private ProductoImpuestoRepository productoImpuestos;
    @Mock private ProductoPrecioHistorialRepository preciosHistorial;
    @Mock private ProductoPresentacionRepository presentaciones;

    private ProductoService service;

    @BeforeEach
    void setUp() {
        service = new ProductoService(
                productos, agrupaciones, marcaService, categoriaService, medidaService, impuestoService,
                precioProductoService, productoPresentacionService, codigosBarras, productoImpuestos,
                preciosHistorial, presentaciones
        );
    }

    @Test
    void listarUsaConsultasBatchSinNMasUnoYAplicaFiltros() {
        Medida unidad = new Medida();
        unidad.setIdMedida(1L);

        Producto p1 = new Producto();
        p1.setIdProducto(10L); p1.setSku("SKU-10"); p1.setDescripcion("Arroz Diana");
        p1.setMedidaInventario(unidad); p1.setActivo(true);

        Producto p2 = new Producto();
        p2.setIdProducto(20L); p2.setSku("SKU-20"); p2.setDescripcion("Arroz Roa");
        p2.setMedidaInventario(unidad); p2.setActivo(true);

        ProductoPrecioHistorial ph1 = new ProductoPrecioHistorial();
        ph1.setProducto(p1); ph1.setPrecioVenta(new BigDecimal("4200.0000"));
        ProductoPrecioHistorial ph2 = new ProductoPrecioHistorial();
        ph2.setProducto(p2); ph2.setPrecioVenta(new BigDecimal("4500.0000"));

        ProductoImpuesto pi1 = new ProductoImpuesto();
        pi1.setIdProducto(10L); pi1.setIdImpuesto(1L); pi1.setActivo(true); pi1.setIncluidoEnPrecio(false);

        PageRequest pageable = PageRequest.of(0, 20);
        when(productos.buscarFiltrado("arroz", true, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(p1, p2), pageable, 2));
        when(preciosHistorial.findVigentesPorProductos(eq(List.of(10L, 20L)), any()))
                .thenReturn(List.of(ph1, ph2));
        when(codigosBarras.findAllByProducto_IdProductoIn(List.of(10L, 20L))).thenReturn(List.of());
        when(presentaciones.findAllByProducto_IdProductoIn(List.of(10L, 20L))).thenReturn(List.of());
        when(productoImpuestos.findAllByIdProductoIn(List.of(10L, 20L))).thenReturn(List.of(pi1));

        Page<ProductoResponse> resultado = service.listar(" arroz ", true, null, pageable);

        assertThat(resultado.getContent()).hasSize(2);
        assertThat(resultado.getContent().get(0).precioVenta()).isEqualByComparingTo("4200.0000");
        assertThat(resultado.getContent().get(0).impuestos()).hasSize(1);
        assertThat(resultado.getContent().get(1).precioVenta()).isEqualByComparingTo("4500.0000");

        verify(preciosHistorial, times(1)).findVigentesPorProductos(eq(List.of(10L, 20L)), any());
        verify(codigosBarras, times(1)).findAllByProducto_IdProductoIn(List.of(10L, 20L));
        verify(presentaciones, times(1)).findAllByProducto_IdProductoIn(List.of(10L, 20L));
        verify(productoImpuestos, times(1)).findAllByIdProductoIn(List.of(10L, 20L));
        verifyNoInteractions(precioProductoService, productoPresentacionService);
    }

    @Test
    void buscarPorCodigoBarrasRechazaProductoInactivo() {
        Producto inactivo = new Producto();
        inactivo.setIdProducto(99L); inactivo.setSku("SKU-99"); inactivo.setActivo(false);
        ProductoCodigoBarras codigo = new ProductoCodigoBarras();
        codigo.setCodigoBarras("7701234567890"); codigo.setProducto(inactivo); codigo.setActivo(true);

        when(codigosBarras.findByCodigoBarrasIgnoreCaseAndActivoTrue("7701234567890"))
                .thenReturn(Optional.of(codigo));

        assertThatThrownBy(() -> service.buscarPorCodigoBarras("7701234567890"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("inactivo");
    }

    @Test
    void actualizarPermiteReasignarCodigoDeBarrasInactivoDeOtroProducto() {
        Medida unidad = new Medida();
        unidad.setIdMedida(1L);

        Producto productoBase = new Producto();
        productoBase.setIdProducto(1L); productoBase.setSku("7702004001917");
        productoBase.setDescripcion("AGUILA ORIGINAL LATA UNIDAD");
        productoBase.setMedidaInventario(unidad); productoBase.setActivo(true);

        Producto productoViejo = new Producto();
        productoViejo.setIdProducto(2L); productoViejo.setSku("7702004001924");

        ProductoCodigoBarras codigoInactivo = new ProductoCodigoBarras();
        codigoInactivo.setCodigoBarras("7702004001924");
        codigoInactivo.setProducto(productoViejo);
        codigoInactivo.setActivo(false);

        when(productos.findById(1L)).thenReturn(Optional.of(productoBase));
        when(productos.existsBySkuIgnoreCaseAndIdProductoNot("7702004001917", 1L)).thenReturn(false);
        when(medidaService.exigir(1L)).thenReturn(unidad);
        when(productos.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(codigosBarras.findAllByProducto_IdProducto(1L)).thenReturn(List.of());
        when(codigosBarras.findByCodigoBarrasIgnoreCase("7702004001924")).thenReturn(Optional.of(codigoInactivo));
        when(codigosBarras.save(any(ProductoCodigoBarras.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productoImpuestos.findAllByIdProducto(1L)).thenReturn(List.of());

        ProductoRequest req = new ProductoRequest(
                "7702004001917", "AGUILA ORIGINAL LATA UNIDAD", null,
                null, null, null, 1L, false, false, null, true, null, null, null,
                List.of(new CodigoBarrasRequest("7702004001924", "EAN13", new BigDecimal("6"), false, true)),
                null, null
        );

        service.actualizar(1L, req, 1L);

        assertThat(codigoInactivo.getProducto().getIdProducto()).isEqualTo(1L);
        assertThat(codigoInactivo.getFactorConversion()).isEqualByComparingTo("6");
        assertThat(codigoInactivo.getActivo()).isTrue();
    }

    @Test
    void actualizarRechazaCodigoDeBarrasActivoDeOtroProducto() {
        Medida unidad = new Medida();
        unidad.setIdMedida(1L);

        Producto productoBase = new Producto();
        productoBase.setIdProducto(1L); productoBase.setSku("7702004001917");
        productoBase.setDescripcion("AGUILA ORIGINAL LATA UNIDAD");
        productoBase.setMedidaInventario(unidad); productoBase.setActivo(true);

        Producto productoViejo = new Producto();
        productoViejo.setIdProducto(2L); productoViejo.setSku("7702004001924");

        ProductoCodigoBarras codigoActivo = new ProductoCodigoBarras();
        codigoActivo.setCodigoBarras("7702004001924");
        codigoActivo.setProducto(productoViejo);
        codigoActivo.setActivo(true);

        when(productos.findById(1L)).thenReturn(Optional.of(productoBase));
        when(productos.existsBySkuIgnoreCaseAndIdProductoNot("7702004001917", 1L)).thenReturn(false);
        when(medidaService.exigir(1L)).thenReturn(unidad);
        when(productos.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(codigosBarras.findAllByProducto_IdProducto(1L)).thenReturn(List.of());
        when(codigosBarras.findByCodigoBarrasIgnoreCase("7702004001924")).thenReturn(Optional.of(codigoActivo));

        ProductoRequest req = new ProductoRequest(
                "7702004001917", "AGUILA ORIGINAL LATA UNIDAD", null,
                null, null, null, 1L, false, false, null, true, null, null, null,
                List.of(new CodigoBarrasRequest("7702004001924", "EAN13", new BigDecimal("6"), false, true)),
                null, null
        );

        assertThatThrownBy(() -> service.actualizar(1L, req, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ya pertenece a otro producto");
    }
}
