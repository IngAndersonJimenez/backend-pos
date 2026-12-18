package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Impuesto;
import com.codevision.pos.domain.entity.catalogo.ProductoImpuesto;
import com.codevision.pos.domain.repository.catalogo.ImpuestoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalculadorImpuestosTest {

    @Mock private ImpuestoRepository impuestoRepository;

    private CalculadorImpuestos calculador;

    @BeforeEach
    void setUp() {
        calculador = new CalculadorImpuestos(impuestoRepository);
    }

    @Test
    void valorFijoNoIncluidoSumaATotalIncrementalYTotalImpuestos() {
        Impuesto bolsa = new Impuesto();
        bolsa.setIdImpuesto(1L);
        bolsa.setCodigo("IBUA");
        bolsa.setTipo("VALOR_FIJO");
        bolsa.setPorcentaje(new BigDecimal("100.0000"));
        bolsa.setActivo(true);

        ProductoImpuesto cfg = new ProductoImpuesto();
        cfg.setIdProducto(10L);
        cfg.setIdImpuesto(1L);
        cfg.setValorEspecifico(new BigDecimal("150.0000"));
        cfg.setIncluidoEnPrecio(false);
        cfg.setActivo(true);

        when(impuestoRepository.findById(1L)).thenReturn(Optional.of(bolsa));

        CalculadorImpuestos.Resultado res = calculador.calcular(
                new BigDecimal("10000.00"), new BigDecimal("3.000"), List.of(cfg));

        assertThat(res.valorTotal()).isEqualByComparingTo("450.00");
        assertThat(res.valorIncremental()).isEqualByComparingTo("450.00");
        assertThat(res.impuestos()).hasSize(1);
        assertThat(res.impuestos().getFirst().base()).isEqualByComparingTo("10000.00");
    }

    @Test
    void valorFijoIncluidoNoIncrementaTotalYReduceBaseGravable() {
        Impuesto fijo = new Impuesto();
        fijo.setIdImpuesto(2L);
        fijo.setCodigo("ICUI");
        fijo.setTipo("VALOR_FIJO");
        fijo.setPorcentaje(new BigDecimal("200.0000"));
        fijo.setActivo(true);

        ProductoImpuesto cfg = new ProductoImpuesto();
        cfg.setIdProducto(10L);
        cfg.setIdImpuesto(2L);
        cfg.setIncluidoEnPrecio(true);
        cfg.setActivo(true);

        when(impuestoRepository.findById(2L)).thenReturn(Optional.of(fijo));

        CalculadorImpuestos.Resultado res = calculador.calcular(
                new BigDecimal("5000.00"), new BigDecimal("2.000"), List.of(cfg));

        assertThat(res.valorTotal()).isEqualByComparingTo("400.00");
        assertThat(res.valorIncremental()).isEqualByComparingTo("0.00");
        assertThat(res.impuestos().getFirst().base()).isEqualByComparingTo("4600.00");
    }

    @Test
    void porcentajeNoIncluidoYPorcentajeIncluidoCalculanCorrectamente() {
        Impuesto iva19 = new Impuesto();
        iva19.setIdImpuesto(3L);
        iva19.setCodigo("IVA19");
        iva19.setTipo("PORCENTAJE");
        iva19.setPorcentaje(new BigDecimal("19.0000"));
        iva19.setActivo(true);

        ProductoImpuesto noIncluido = new ProductoImpuesto();
        noIncluido.setIdImpuesto(3L);
        noIncluido.setIncluidoEnPrecio(false);

        when(impuestoRepository.findById(3L)).thenReturn(Optional.of(iva19));

        CalculadorImpuestos.Resultado resNoInc = calculador.calcular(
                new BigDecimal("10000.00"), BigDecimal.ONE, List.of(noIncluido));
        assertThat(resNoInc.valorTotal()).isEqualByComparingTo("1900.00");
        assertThat(resNoInc.valorIncremental()).isEqualByComparingTo("1900.00");

        ProductoImpuesto incluido = new ProductoImpuesto();
        incluido.setIdImpuesto(3L);
        incluido.setIncluidoEnPrecio(true);

        CalculadorImpuestos.Resultado resInc = calculador.calcular(
                new BigDecimal("11900.00"), BigDecimal.ONE, List.of(incluido));
        assertThat(resInc.valorTotal()).isEqualByComparingTo("1900.00");
        assertThat(resInc.valorIncremental()).isEqualByComparingTo("0.00");
        assertThat(resInc.impuestos().getFirst().base()).isEqualByComparingTo("10000.00");
    }
}
