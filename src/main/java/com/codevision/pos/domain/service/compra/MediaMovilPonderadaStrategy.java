package com.codevision.pos.domain.service.compra;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Implementación estadística en Java puro inspirada y mejorada respecto a SugeridoCompras.py:
 * <ul>
 *   <li>Construye una serie mensual continua desde el primer mes con venta dentro de la ventana
 *       (evitando "ceros falsos" para productos recién lanzados).</li>
 *   <li>Pronostica la demanda usando media móvil ponderada (mayor peso a meses recientes).</li>
 *   <li>Calcula stock de seguridad estadístico: Z * sigma * sqrt(leadTimeDias / 30).</li>
 *   <li>Ejecuta backtesting rodante (MAE, RMSE, WAPE) para exponer un nivel de confianza real.</li>
 * </ul>
 */
@Component
public class MediaMovilPonderadaStrategy implements ForecastStrategy {

    private static final int VENTANA_PONDERADA = 3;
    private static final double DIAS_MES = 30.0;
    private static final BigDecimal ZERO_QTY = new BigDecimal("0.000");

    @Override
    public ForecastResult evaluar(Map<YearMonth, BigDecimal> ventasPorMes,
                                  YearMonth ultimoMesCerrado,
                                  int mesesHistorial,
                                  int diasReposicion,
                                  int diasCobertura,
                                  BigDecimal nivelServicioZ) {
        if (ventasPorMes == null || ventasPorMes.isEmpty() || mesesHistorial <= 0) {
            return ForecastResult.SIN_DATOS;
        }

        YearMonth inicioVentana = ultimoMesCerrado.minusMonths(mesesHistorial - 1L);
        YearMonth primerMesConVenta = null;
        for (YearMonth mes = inicioVentana; !mes.isAfter(ultimoMesCerrado); mes = mes.plusMonths(1)) {
            BigDecimal qty = ventasPorMes.getOrDefault(mes, BigDecimal.ZERO);
            if (qty != null && qty.signum() > 0) {
                primerMesConVenta = mes;
                break;
            }
        }

        if (primerMesConVenta == null) {
            return ForecastResult.SIN_DATOS;
        }

        List<Double> serie = new ArrayList<>();
        for (YearMonth mes = primerMesConVenta; !mes.isAfter(ultimoMesCerrado); mes = mes.plusMonths(1)) {
            BigDecimal qty = ventasPorMes.getOrDefault(mes, BigDecimal.ZERO);
            double valor = (qty == null || qty.signum() < 0) ? 0.0 : qty.doubleValue();
            serie.add(valor);
        }

        int n = serie.size();
        double forecastMensual = mediaMovilPonderada(serie, n, VENTANA_PONDERADA);
        double ddp = forecastMensual / DIAS_MES;
        int horizonteDias = Math.max(1, diasReposicion + diasCobertura);
        double demandaHorizonte = ddp * horizonteDias;

        // Desviación estándar muestral (ddof=1) sobre la serie reciente para stock de seguridad.
        double stockSeguridad = 0.0;
        if (n >= 2 && diasReposicion > 0 && nivelServicioZ != null && nivelServicioZ.signum() > 0) {
            double sigma = desviacionEstandarMuestral(serie);
            stockSeguridad = Math.max(0.0, nivelServicioZ.doubleValue() * sigma * Math.sqrt(diasReposicion / DIAS_MES));
        }

        // Backtesting rodante cuando existen al menos (VENTANA_PONDERADA + 1) meses observados.
        BigDecimal mae = null;
        BigDecimal rmse = null;
        BigDecimal wape = null;
        NivelConfianza confianza;

        if (n > VENTANA_PONDERADA) {
            double sumAbsErr = 0.0;
            double sumSqErr = 0.0;
            double sumReal = 0.0;
            int pasos = n - VENTANA_PONDERADA;

            for (int i = VENTANA_PONDERADA; i < n; i++) {
                double pred = mediaMovilPonderada(serie, i, VENTANA_PONDERADA);
                double real = serie.get(i);
                double err = real - pred;
                sumAbsErr += Math.abs(err);
                sumSqErr += err * err;
                sumReal += Math.abs(real);
            }

            double maeVal = sumAbsErr / pasos;
            double rmseVal = Math.sqrt(sumSqErr / pasos);
            double wapeVal = sumReal == 0.0 ? 0.0 : (sumAbsErr / sumReal) * 100.0;

            mae = scale(maeVal, 2);
            rmse = scale(rmseVal, 2);
            wape = scale(wapeVal, 2);
            confianza = clasificarConfianza(n, wapeVal);
        } else {
            confianza = n >= 2 ? NivelConfianza.BAJA : NivelConfianza.SIN_HISTORIAL;
        }

        return new ForecastResult(
                n,
                scale(ddp, 3),
                scale(forecastMensual, 3),
                scale(demandaHorizonte, 3),
                scale(stockSeguridad, 3),
                mae,
                rmse,
                wape,
                confianza
        );
    }

    /**
     * Media móvil ponderada lineal sobre los últimos {@code ventana} elementos antes de {@code hastaExclusivo}:
     * el mes más reciente tiene peso k, el anterior k-1, ..., el más antiguo peso 1.
     */
    private double mediaMovilPonderada(List<Double> serie, int hastaExclusivo, int ventana) {
        int k = Math.min(ventana, hastaExclusivo);
        if (k <= 0) {
            return 0.0;
        }
        int inicio = hastaExclusivo - k;
        double sumaPonderada = 0.0;
        int sumaPesos = 0;
        for (int i = 0; i < k; i++) {
            int peso = i + 1;
            sumaPonderada += serie.get(inicio + i) * peso;
            sumaPesos += peso;
        }
        return sumaPesos == 0 ? 0.0 : sumaPonderada / sumaPesos;
    }

    private double desviacionEstandarMuestral(List<Double> valores) {
        int n = valores.size();
        if (n < 2) {
            return 0.0;
        }
        double media = 0.0;
        for (double v : valores) {
            media += v;
        }
        media /= n;

        double sumSq = 0.0;
        for (double v : valores) {
            double diff = v - media;
            sumSq += diff * diff;
        }
        return Math.sqrt(sumSq / (n - 1));
    }

    private NivelConfianza clasificarConfianza(int mesesObservados, double wapePct) {
        if (mesesObservados >= 6 && wapePct <= 25.0) {
            return NivelConfianza.ALTA;
        }
        if (mesesObservados >= 4 && wapePct <= 45.0) {
            return NivelConfianza.MEDIA;
        }
        return NivelConfianza.BAJA;
    }

    private BigDecimal scale(double value, int scale) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return ZERO_QTY.setScale(scale, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP);
    }
}
