package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.promociones.Promocion;
import com.codevision.pos.domain.entity.promociones.PromocionProducto;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.promociones.PromocionProductoRepository;
import com.codevision.pos.domain.repository.promociones.PromocionRepository;
import com.codevision.pos.domain.service.dto.promocion.PromocionRequest;
import com.codevision.pos.domain.service.dto.promocion.PromocionResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromocionServiceYEvaluadorTest {

    @Mock private PromocionRepository promociones;
    @Mock private PromocionProductoRepository productosPromocion;
    @Mock private EmpresaRepository empresas;
    @Mock private ProductoRepository productos;
    @Mock private UsuarioRepository usuarios;

    @Test
    void evaluadorCalculaLosCuatroTiposYEligeElMayorAhorro() {
        EvaluadorPromociones evaluador = new EvaluadorPromociones();
        BigDecimal qty = new BigDecimal("4.000");
        BigDecimal unit = new BigDecimal("5000.0000");
        BigDecimal bruto = new BigDecimal("20000.00");

        Promocion pct10 = promo(1L, "10% OFF", "PORCENTAJE", new BigDecimal("10"));
        Promocion fijo800 = promo(2L, "$800 por unidad", "VALOR_FIJO", new BigDecimal("800"));
        Promocion especial = promo(3L, "Precio $4000", "PRECIO_ESPECIAL", new BigDecimal("4000"));
        Promocion dosPorUno = promo(4L, "2x1", "CANTIDAD_X_PRECIO", new BigDecimal("2"));

        assertThat(evaluador.evaluarMejor(List.of(pct10), qty, unit, bruto).descuento())
                .isEqualByComparingTo("2000.00");
        assertThat(evaluador.evaluarMejor(List.of(fijo800), qty, unit, bruto).descuento())
                .isEqualByComparingTo("3200.00");
        assertThat(evaluador.evaluarMejor(List.of(especial), qty, unit, bruto).descuento())
                .isEqualByComparingTo("4000.00");
        assertThat(evaluador.evaluarMejor(List.of(dosPorUno), qty, unit, bruto).descuento())
                .isEqualByComparingTo("10000.00");

        // Cuando compiten todas, elige la mejor (2x1 = $10.000)
        EvaluadorPromociones.Resultado mejor = evaluador.evaluarMejor(
                List.of(pct10, fijo800, especial, dosPorUno), qty, unit, bruto);
        assertThat(mejor.promocionId()).isEqualTo(4L);
        assertThat(mejor.descuento()).isEqualByComparingTo("10000.00");
    }

    @Test
    void promocionServiceCreaActivaYFinalizaConValidaciones() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L); empresa.setActivo(true);
        Usuario actor = new Usuario(); actor.setIdUsuario(10L); actor.setEmpresa(empresa); actor.setActivo(true);
        Producto prod = new Producto(); prod.setIdProducto(7L); prod.setSku("SKU-7"); prod.setDescripcion("Café 500g");

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
        when(productos.existsById(7L)).thenReturn(true);
        when(productos.findAllById(List.of(7L))).thenReturn(List.of(prod));
        when(promociones.save(any(Promocion.class))).thenAnswer(inv -> {
            Promocion p = inv.getArgument(0);
            if (p.getIdPromocion() == null) p.setIdPromocion(50L);
            return p;
        });

        PromocionProducto rel = new PromocionProducto();
        rel.setIdPromocion(50L); rel.setIdProducto(7L);
        when(productosPromocion.findAllByIdPromocion(50L)).thenReturn(List.of(rel));

        PromocionService service = new PromocionService(promociones, productosPromocion, empresas, productos, usuarios);

        LocalDateTime inicio = LocalDateTime.now().minusHours(1);
        LocalDateTime fin = LocalDateTime.now().plusDays(5);

        PromocionResponse borrador = service.registrarBorrador(
                new PromocionRequest(1L, "Semana del Café", "15% en café", "PORCENTAJE",
                        new BigDecimal("15"), inicio, fin, List.of(7L)),
                10L);
        assertThat(borrador.id()).isEqualTo(50L);
        assertThat(borrador.estado()).isEqualTo("BORRADOR");
        assertThat(borrador.vigente()).isFalse();

        Promocion entity = promo(50L, "Semana del Café", "PORCENTAJE", new BigDecimal("15"));
        entity.setEmpresa(empresa);
        entity.setFechaInicio(inicio);
        entity.setFechaFin(fin);
        entity.setEstado("BORRADOR");
        when(promociones.findById(50L)).thenReturn(Optional.of(entity));

        PromocionResponse activa = service.activar(50L, 10L);
        assertThat(activa.estado()).isEqualTo("ACTIVA");
        assertThat(activa.vigente()).isTrue();

        PromocionResponse finalizada = service.finalizar(50L, 10L);
        assertThat(finalizada.estado()).isEqualTo("FINALIZADA");

        assertThatThrownBy(() -> service.registrarBorrador(
                new PromocionRequest(1L, "Error %", null, "PORCENTAJE",
                        new BigDecimal("120"), inicio, fin, List.of(7L)), 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100%");
    }

    private static Promocion promo(Long id, String nombre, String tipo, BigDecimal valor) {
        Promocion p = new Promocion();
        p.setIdPromocion(id);
        p.setNombre(nombre);
        p.setTipo(tipo);
        p.setValor(valor);
        return p;
    }
}
