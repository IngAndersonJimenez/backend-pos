package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.promociones.Promocion;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Motor de evaluación de promociones vigentes sobre una línea de venta.
 * Selecciona la promoción que otorga el mayor ahorro sin acumular múltiples campañas sobre un mismo ítem.
 */
@Component
public class EvaluadorPromociones {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal CIEN = new BigDecimal("100");

    public Resultado evaluarMejor(List<Promocion> vigentes,
                                  BigDecimal cantidadBase,
                                  BigDecimal precioUnitario,
                                  BigDecimal bruto) {
        if (vigentes == null || vigentes.isEmpty()
                || cantidadBase == null || cantidadBase.signum() <= 0
                || precioUnitario == null || precioUnitario.signum() <= 0
                || bruto == null || bruto.signum() <= 0) {
            return Resultado.SIN_PROMOCION;
        }

        BigDecimal mejorDescuento = ZERO;
        Promocion mejorPromocion = null;

        for (Promocion promo : vigentes) {
            if (promo == null || promo.getTipo() == null || promo.getValor() == null) continue;
            BigDecimal descuento = calcularParaPromocion(promo, cantidadBase, precioUnitario, bruto);
            if (descuento.compareTo(mejorDescuento) > 0) {
                mejorDescuento = descuento;
                mejorPromocion = promo;
            }
        }

        if (mejorPromocion == null || mejorDescuento.signum() <= 0) {
            return Resultado.SIN_PROMOCION;
        }
        return new Resultado(mejorPromocion.getIdPromocion(), mejorPromocion.getNombre(), mejorDescuento);
    }

    private BigDecimal calcularParaPromocion(Promocion promo,
                                             BigDecimal cantidadBase,
                                             BigDecimal precioUnitario,
                                             BigDecimal bruto) {
        BigDecimal valor = promo.getValor();
        if (valor.signum() <= 0) {
            return ZERO;
        }
        BigDecimal descuento = switch (promo.getTipo().trim().toUpperCase()) {
            case "PORCENTAJE" -> {
                BigDecimal pct = valor.min(CIEN);
                yield bruto.multiply(pct).divide(CIEN, 2, RoundingMode.HALF_UP);
            }
            case "VALOR_FIJO" -> valor.multiply(cantidadBase).setScale(2, RoundingMode.HALF_UP);
            case "PRECIO_ESPECIAL" -> {
                if (valor.compareTo(precioUnitario) >= 0) {
                    yield ZERO;
                }
                yield precioUnitario.subtract(valor).multiply(cantidadBase).setScale(2, RoundingMode.HALF_UP);
            }
            case "CANTIDAD_X_PRECIO" -> {
                // Convención: valor = N (ej. 2 para 2x1, 3 para 3x2) -> por cada N unidades completas, 1 unidad es gratis.
                int n = valor.setScale(0, RoundingMode.DOWN).intValue();
                if (n < 2) {
                    yield ZERO;
                }
                BigDecimal grupos = cantidadBase.divide(BigDecimal.valueOf(n), 0, RoundingMode.DOWN);
                if (grupos.signum() <= 0) {
                    yield ZERO;
                }
                yield grupos.multiply(precioUnitario).setScale(2, RoundingMode.HALF_UP);
            }
            default -> ZERO;
        };

        if (descuento.signum() < 0) {
            return ZERO;
        }
        return descuento.min(bruto).setScale(2, RoundingMode.HALF_UP);
    }

    public record Resultado(Long promocionId, String nombrePromocion, BigDecimal descuento) {
        public static final Resultado SIN_PROMOCION = new Resultado(null, null, ZERO);
    }
}
