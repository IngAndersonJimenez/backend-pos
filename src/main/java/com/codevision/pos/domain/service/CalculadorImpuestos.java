package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Impuesto;
import com.codevision.pos.domain.entity.catalogo.ProductoImpuesto;
import com.codevision.pos.domain.repository.catalogo.ImpuestoRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Component
public class CalculadorImpuestos {
    private static final int MONEY_SCALE = 2;
    private final ImpuestoRepository impuestoRepository;

    public CalculadorImpuestos(ImpuestoRepository impuestoRepository) {
        this.impuestoRepository = impuestoRepository;
    }

    public Resultado calcular(BigDecimal base, BigDecimal cantidadBase, List<ProductoImpuesto> configuraciones) {
        BigDecimal totalIncremental = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalImpuestos = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        List<ImpuestoCalculado> impuestos = new ArrayList<>();
        for (ProductoImpuesto configuracion : configuraciones) {
            Impuesto impuesto = impuestoRepository.findById(configuracion.getIdImpuesto())
                    .orElseThrow(() -> new IllegalStateException("No existe el impuesto " + configuracion.getIdImpuesto()));
            if (!Boolean.TRUE.equals(impuesto.getActivo())) continue;

            BigDecimal tasa = impuesto.getPorcentaje() == null ? BigDecimal.ZERO : impuesto.getPorcentaje();
            BigDecimal valor;
            BigDecimal baseGravable = base;
            if ("VALOR_FIJO".equalsIgnoreCase(impuesto.getTipo())) {
                BigDecimal valorUnitario = configuracion.getValorEspecifico() != null
                        ? configuracion.getValorEspecifico() : tasa;
                valor = valorUnitario.multiply(cantidadBase);
                if (Boolean.TRUE.equals(configuracion.getIncluidoEnPrecio())) {
                    baseGravable = base.subtract(valor);
                } else {
                    totalIncremental = totalIncremental.add(valor.setScale(MONEY_SCALE, RoundingMode.HALF_UP));
                }
            } else if (Boolean.TRUE.equals(configuracion.getIncluidoEnPrecio())) {
                BigDecimal denominador = BigDecimal.valueOf(100).add(tasa);
                valor = denominador.signum() == 0 ? BigDecimal.ZERO
                        : base.multiply(tasa).divide(denominador, 8, RoundingMode.HALF_UP);
                baseGravable = base.subtract(valor);
            } else {
                valor = base.multiply(tasa).divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP);
                totalIncremental = totalIncremental.add(valor.setScale(MONEY_SCALE, RoundingMode.HALF_UP));
            }
            BigDecimal valorRedondeado = valor.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            totalImpuestos = totalImpuestos.add(valorRedondeado);
            impuestos.add(new ImpuestoCalculado(impuesto, tasa, baseGravable.setScale(MONEY_SCALE, RoundingMode.HALF_UP), valorRedondeado));
        }
        return new Resultado(List.copyOf(impuestos), totalImpuestos.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                totalIncremental.setScale(MONEY_SCALE, RoundingMode.HALF_UP));
    }

    public record ImpuestoCalculado(Impuesto impuesto, BigDecimal tasa, BigDecimal base, BigDecimal valor) { }
    public record Resultado(List<ImpuestoCalculado> impuestos, BigDecimal valorTotal, BigDecimal valorIncremental) { }
}
