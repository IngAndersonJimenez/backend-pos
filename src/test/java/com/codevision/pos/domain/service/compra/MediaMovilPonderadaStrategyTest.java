package com.codevision.pos.domain.service.compra;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MediaMovilPonderadaStrategyTest {

    private final MediaMovilPonderadaStrategy strategy = new MediaMovilPonderadaStrategy();

    @Test
    void retornaSinDatosCuandoNoHayVentas() {
        ForecastStrategy.ForecastResult result = strategy.evaluar(
                Map.of(), YearMonth.of(2026, 11), 6, 7, 15, new BigDecimal("1.645")
        );

        assertThat(result.mesesObservados()).isZero();
        assertThat(result.confianza()).isEqualTo(ForecastStrategy.NivelConfianza.SIN_HISTORIAL);
        assertThat(result.demandaHorizonte()).isEqualByComparingTo("0.000");
        assertThat(result.stockSeguridadEstadistico()).isEqualByComparingTo("0.000");
        assertThat(result.wape()).isNull();
    }

    @Test
    void evitaCerosFalsosEnProductoNuevo() {
        Map<YearMonth, BigDecimal> ventas = new LinkedHashMap<>();
        ventas.put(YearMonth.of(2026, 10), new BigDecimal("30"));
        ventas.put(YearMonth.of(2026, 11), new BigDecimal("60"));

        ForecastStrategy.ForecastResult result = strategy.evaluar(
                ventas, YearMonth.of(2026, 11), 6, 7, 15, new BigDecimal("1.645")
        );

        // Solo observa oct y nov (2 meses), no rellena jun-sep con 0.
        assertThat(result.mesesObservados()).isEqualTo(2);
        // Media móvil ponderada: (30*1 + 60*2) / 3 = 50.000
        assertThat(result.demandaMensualProyectada()).isEqualByComparingTo("50.000");
        assertThat(result.demandaDiariaPromedio()).isEqualByComparingTo("1.667");
        assertThat(result.stockSeguridadEstadistico()).isGreaterThan(BigDecimal.ZERO);
        assertThat(result.confianza()).isEqualTo(ForecastStrategy.NivelConfianza.BAJA);
        assertThat(result.wape()).isNull();
    }

    @Test
    void calculaBacktestingYConfianzaAltaEnSerieEstable() {
        Map<YearMonth, BigDecimal> ventas = new LinkedHashMap<>();
        ventas.put(YearMonth.of(2026, 6), new BigDecimal("100"));
        ventas.put(YearMonth.of(2026, 7), new BigDecimal("102"));
        ventas.put(YearMonth.of(2026, 8), new BigDecimal("98"));
        ventas.put(YearMonth.of(2026, 9), new BigDecimal("101"));
        ventas.put(YearMonth.of(2026, 10), new BigDecimal("99"));
        ventas.put(YearMonth.of(2026, 11), new BigDecimal("100"));

        ForecastStrategy.ForecastResult result = strategy.evaluar(
                ventas, YearMonth.of(2026, 11), 6, 7, 15, new BigDecimal("1.645")
        );

        assertThat(result.mesesObservados()).isEqualTo(6);
        assertThat(result.confianza()).isEqualTo(ForecastStrategy.NivelConfianza.ALTA);
        assertThat(result.mae()).isNotNull();
        assertThat(result.rmse()).isNotNull();
        assertThat(result.wape()).isNotNull();
        assertThat(result.wape()).isLessThan(new BigDecimal("10.00"));
        // Horizonte = 7 + 15 = 22 días
        assertThat(result.demandaHorizonte()).isGreaterThan(new BigDecimal("70.000"));
    }

    @Test
    void ponderaMayorPesoAMesesRecientesEnTendenciaCreciente() {
        Map<YearMonth, BigDecimal> ventas = new LinkedHashMap<>();
        ventas.put(YearMonth.of(2026, 9), new BigDecimal("30"));
        ventas.put(YearMonth.of(2026, 10), new BigDecimal("60"));
        ventas.put(YearMonth.of(2026, 11), new BigDecimal("90"));

        ForecastStrategy.ForecastResult result = strategy.evaluar(
                ventas, YearMonth.of(2026, 11), 6, 7, 15, new BigDecimal("1.645")
        );

        // Media simple sería 60; ponderada (30*1 + 60*2 + 90*3)/6 = 70.000
        assertThat(result.demandaMensualProyectada()).isEqualByComparingTo("70.000");
    }

    @Test
    void rellenaMesesIntermediosSinVentaConCero() {
        Map<YearMonth, BigDecimal> ventas = new LinkedHashMap<>();
        ventas.put(YearMonth.of(2026, 8), new BigDecimal("60"));
        // sep y oct vacíos -> 0
        ventas.put(YearMonth.of(2026, 11), new BigDecimal("60"));

        ForecastStrategy.ForecastResult result = strategy.evaluar(
                ventas, YearMonth.of(2026, 11), 6, 7, 15, new BigDecimal("1.645")
        );

        assertThat(result.mesesObservados()).isEqualTo(4);
        assertThat(result.wape()).isNotNull();
        // Últimos 3 meses: sep=0 (peso 1), oct=0 (peso 2), nov=60 (peso 3) => 180/6 = 30.000
        assertThat(result.demandaMensualProyectada()).isEqualByComparingTo("30.000");
    }
}
