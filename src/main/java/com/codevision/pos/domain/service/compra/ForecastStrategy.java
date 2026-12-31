package com.codevision.pos.domain.service.compra;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;

/**
 * Estrategia de pronóstico de demanda y stock de seguridad para sugerido de compras.
 * Permite intercambiar o extender el modelo (ej. media móvil ponderada, suavizamiento exponencial
 * o servicio ML externo) sin acoplar {@link SugeridoCompraService}.
 */
public interface ForecastStrategy {

    ForecastResult evaluar(Map<YearMonth, BigDecimal> ventasPorMes,
                           YearMonth ultimoMesCerrado,
                           int mesesHistorial,
                           int diasReposicion,
                           int diasCobertura,
                           BigDecimal nivelServicioZ);

    enum NivelConfianza {
        ALTA,
        MEDIA,
        BAJA,
        SIN_HISTORIAL
    }

    record ForecastResult(
            int mesesObservados,
            BigDecimal demandaDiariaPromedio,
            BigDecimal demandaMensualProyectada,
            BigDecimal demandaHorizonte,
            BigDecimal stockSeguridadEstadistico,
            BigDecimal mae,
            BigDecimal rmse,
            BigDecimal wape,
            NivelConfianza confianza
    ) {
        public static final ForecastResult SIN_DATOS = new ForecastResult(
                0,
                BigDecimal.ZERO.setScale(3),
                BigDecimal.ZERO.setScale(3),
                BigDecimal.ZERO.setScale(3),
                BigDecimal.ZERO.setScale(3),
                null,
                null,
                null,
                NivelConfianza.SIN_HISTORIAL
        );
    }
}
