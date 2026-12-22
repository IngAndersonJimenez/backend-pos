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

    @Test
    void tarifasIvaColombia5Y0YRedondeoIncluidoExacto() {
        Impuesto iva5 = new Impuesto();
        iva5.setIdImpuesto(4L); iva5.setCodigo("IVA5"); iva5.setTipo("PORCENTAJE");
        iva5.setPorcentaje(new BigDecimal("5.0000")); iva5.setActivo(true);

        Impuesto iva0 = new Impuesto();
        iva0.setIdImpuesto(5L); iva0.setCodigo("IVA0"); iva0.setTipo("PORCENTAJE");
        iva0.setPorcentaje(new BigDecimal("0.0000")); iva0.setActivo(true);

        Impuesto iva19 = new Impuesto();
        iva19.setIdImpuesto(6L); iva19.setCodigo("IVA19"); iva19.setTipo("PORCENTAJE");
        iva19.setPorcentaje(new BigDecimal("19.0000")); iva19.setActivo(true);

        when(impuestoRepository.findById(4L)).thenReturn(Optional.of(iva5));
        when(impuestoRepository.findById(5L)).thenReturn(Optional.of(iva0));
        when(impuestoRepository.findById(6L)).thenReturn(Optional.of(iva19));

        ProductoImpuesto cfg5 = new ProductoImpuesto(); cfg5.setIdImpuesto(4L); cfg5.setIncluidoEnPrecio(false);
        CalculadorImpuestos.Resultado res5 = calculador.calcular(new BigDecimal("20000.00"), BigDecimal.ONE, List.of(cfg5));
        assertThat(res5.valorTotal()).isEqualByComparingTo("1000.00");
        assertThat(res5.valorIncremental()).isEqualByComparingTo("1000.00");

        ProductoImpuesto cfg0 = new ProductoImpuesto(); cfg0.setIdImpuesto(5L); cfg0.setIncluidoEnPrecio(false);
        CalculadorImpuestos.Resultado res0 = calculador.calcular(new BigDecimal("20000.00"), BigDecimal.ONE, List.of(cfg0));
        assertThat(res0.valorTotal()).isEqualByComparingTo("0.00");
        assertThat(res0.valorIncremental()).isEqualByComparingTo("0.00");

        // Redondeo exacto: base + valor == 1000.00 sin pérdida de centavos
        ProductoImpuesto cfg19Inc = new ProductoImpuesto(); cfg19Inc.setIdImpuesto(6L); cfg19Inc.setIncluidoEnPrecio(true);
        CalculadorImpuestos.Resultado resRedondeo = calculador.calcular(new BigDecimal("1000.00"), BigDecimal.ONE, List.of(cfg19Inc));
        assertThat(resRedondeo.valorTotal()).isEqualByComparingTo("159.66");
        assertThat(resRedondeo.impuestos().getFirst().base()).isEqualByComparingTo("840.34");
        assertThat(resRedondeo.impuestos().getFirst().base().add(resRedondeo.valorTotal())).isEqualByComparingTo("1000.00");
    }

    @Test
    void multiplesImpuestosPorcentualesIncluidosUsanBaseGravableComun() {
        Impuesto iva19 = new Impuesto();
        iva19.setIdImpuesto(10L); iva19.setCodigo("IVA19"); iva19.setTipo("PORCENTAJE");
        iva19.setPorcentaje(new BigDecimal("19.0000")); iva19.setActivo(true);

        Impuesto icui10 = new Impuesto();
        icui10.setIdImpuesto(11L); icui10.setCodigo("ICUI10"); icui10.setTipo("PORCENTAJE");
        icui10.setPorcentaje(new BigDecimal("10.0000")); icui10.setActivo(true);

        when(impuestoRepository.findById(10L)).thenReturn(Optional.of(iva19));
        when(impuestoRepository.findById(11L)).thenReturn(Optional.of(icui10));

        ProductoImpuesto p1 = new ProductoImpuesto(); p1.setIdImpuesto(10L); p1.setIncluidoEnPrecio(true);
        ProductoImpuesto p2 = new ProductoImpuesto(); p2.setIdImpuesto(11L); p2.setIncluidoEnPrecio(true);

        CalculadorImpuestos.Resultado res = calculador.calcular(new BigDecimal("12900.00"), BigDecimal.ONE, List.of(p1, p2));

        assertThat(res.valorIncremental()).isEqualByComparingTo("0.00");
        assertThat(res.valorTotal()).isEqualByComparingTo("2900.00");
        assertThat(res.impuestos()).hasSize(2);
        assertThat(res.impuestos().get(0).base()).isEqualByComparingTo("10000.00");
        assertThat(res.impuestos().get(0).valor()).isEqualByComparingTo("1900.00");
        assertThat(res.impuestos().get(1).base()).isEqualByComparingTo("10000.00");
        assertThat(res.impuestos().get(1).valor()).isEqualByComparingTo("1000.00");
    }

    @Test
    void impuestoServiceRechazaPorcentajeMayorACienPeroPermiteValorFijo() {
        ImpuestoService impService = new ImpuestoService(impuestoRepository);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> impService.crear(
                new com.codevision.pos.domain.service.dto.catalogo.ImpuestoRequest(
                        "MALO", "Porcentaje inválido", new BigDecimal("120.0000"), "PORCENTAJE", true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("0 y 100");
    }

    @Test
    void impuestosSaludables2026Icui20EIbua68ConIvaSinImpuestoSobreImpuesto() {
        Impuesto iva19 = new Impuesto();
        iva19.setIdImpuesto(20L); iva19.setCodigo("IVA19"); iva19.setTipo("PORCENTAJE");
        iva19.setPorcentaje(new BigDecimal("19.0000")); iva19.setActivo(true);

        Impuesto icui20 = new Impuesto();
        icui20.setIdImpuesto(21L); icui20.setCodigo("ICUI20"); icui20.setTipo("PORCENTAJE");
        icui20.setPorcentaje(new BigDecimal("20.0000")); icui20.setActivo(true);

        Impuesto ibua68 = new Impuesto();
        ibua68.setIdImpuesto(22L); ibua68.setCodigo("IBUA68"); ibua68.setTipo("VALOR_FIJO");
        ibua68.setPorcentaje(new BigDecimal("68.0000")); ibua68.setActivo(true);

        when(impuestoRepository.findById(20L)).thenReturn(Optional.of(iva19));
        when(impuestoRepository.findById(21L)).thenReturn(Optional.of(icui20));
        when(impuestoRepository.findById(22L)).thenReturn(Optional.of(ibua68));

        // 1. Comestible ultraprocesado $10.000 + IVA 19% + ICUI 20% (no incluidos)
        ProductoImpuesto pIvaNoInc = new ProductoImpuesto(); pIvaNoInc.setIdImpuesto(20L); pIvaNoInc.setIncluidoEnPrecio(false);
        ProductoImpuesto pIcuiNoInc = new ProductoImpuesto(); pIcuiNoInc.setIdImpuesto(21L); pIcuiNoInc.setIncluidoEnPrecio(false);
        CalculadorImpuestos.Resultado resIcui = calculador.calcular(
                new BigDecimal("10000.00"), BigDecimal.ONE, List.of(pIvaNoInc, pIcuiNoInc));
        assertThat(resIcui.valorTotal()).isEqualByComparingTo("3900.00");
        assertThat(resIcui.valorIncremental()).isEqualByComparingTo("3900.00");

        // 2. Bebida 600 ml (>=9g/100ml): IBUA = 6 * $68 = $408 + IVA 19% ambos incluidos en $3.978
        ProductoImpuesto pIvaInc = new ProductoImpuesto(); pIvaInc.setIdImpuesto(20L); pIvaInc.setIncluidoEnPrecio(true);
        ProductoImpuesto pIbuaInc = new ProductoImpuesto(); pIbuaInc.setIdImpuesto(22L);
        pIbuaInc.setValorEspecifico(new BigDecimal("408.0000")); pIbuaInc.setIncluidoEnPrecio(true);
        CalculadorImpuestos.Resultado resIbuaAmbosInc = calculador.calcular(
                new BigDecimal("3978.00"), BigDecimal.ONE, List.of(pIvaInc, pIbuaInc));
        assertThat(resIbuaAmbosInc.valorIncremental()).isEqualByComparingTo("0.00");
        assertThat(resIbuaAmbosInc.valorTotal()).isEqualByComparingTo("978.00");
        assertThat(resIbuaAmbosInc.impuestos().get(0).base()).isEqualByComparingTo("3000.00");
        assertThat(resIbuaAmbosInc.impuestos().get(0).valor()).isEqualByComparingTo("570.00");
        assertThat(resIbuaAmbosInc.impuestos().get(1).valor()).isEqualByComparingTo("408.00");

        // 3. Bebida 600 ml: IBUA ($408) incluido en $3.408 + IVA 19% no incluido -> IVA solo sobre $3.000 ($570)
        CalculadorImpuestos.Resultado resMixto = calculador.calcular(
                new BigDecimal("3408.00"), BigDecimal.ONE, List.of(pIvaNoInc, pIbuaInc));
        assertThat(resMixto.impuestos().get(0).base()).isEqualByComparingTo("3000.00");
        assertThat(resMixto.impuestos().get(0).valor()).isEqualByComparingTo("570.00");
        assertThat(resMixto.valorIncremental()).isEqualByComparingTo("570.00");
        assertThat(resMixto.valorTotal()).isEqualByComparingTo("978.00");
    }
}
