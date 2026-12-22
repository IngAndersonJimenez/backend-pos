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
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private final ImpuestoRepository impuestoRepository;

    public CalculadorImpuestos(ImpuestoRepository impuestoRepository) {
        this.impuestoRepository = impuestoRepository;
    }

    public Resultado calcular(BigDecimal base, BigDecimal cantidadBase, List<ProductoImpuesto> configuraciones) {
        BigDecimal baseSegura = base == null ? BigDecimal.ZERO : base;
        BigDecimal cantidadSegura = cantidadBase == null ? BigDecimal.ZERO : cantidadBase;
        BigDecimal totalIncremental = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalImpuestos = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        List<ImpuestoCalculado> impuestos = new ArrayList<>();

        if (configuraciones == null || configuraciones.isEmpty()) {
            return new Resultado(List.of(), totalImpuestos, totalIncremental);
        }

        record Resuelto(ProductoImpuesto cfg, Impuesto impuesto, BigDecimal tasa) { }
        List<Resuelto> activos = new ArrayList<>();
        BigDecimal fijosIncluidos = BigDecimal.ZERO;
        BigDecimal sumaTasasPorcentualesIncluidas = BigDecimal.ZERO;
        int countPorcentualesIncluidos = 0;

        for (ProductoImpuesto configuracion : configuraciones) {
            Impuesto impuesto = impuestoRepository.findById(configuracion.getIdImpuesto())
                    .orElseThrow(() -> new IllegalStateException("No existe el impuesto " + configuracion.getIdImpuesto()));
            if (!Boolean.TRUE.equals(impuesto.getActivo())) continue;

            BigDecimal tasa = impuesto.getPorcentaje() == null ? BigDecimal.ZERO : impuesto.getPorcentaje();
            activos.add(new Resuelto(configuracion, impuesto, tasa));

            if (Boolean.TRUE.equals(configuracion.getIncluidoEnPrecio())) {
                if ("VALOR_FIJO".equalsIgnoreCase(impuesto.getTipo())) {
                    BigDecimal valorUnitario = configuracion.getValorEspecifico() != null
                            ? configuracion.getValorEspecifico() : tasa;
                    fijosIncluidos = fijosIncluidos.add(
                            valorUnitario.multiply(cantidadSegura).setScale(MONEY_SCALE, RoundingMode.HALF_UP));
                } else {
                    sumaTasasPorcentualesIncluidas = sumaTasasPorcentualesIncluidas.add(tasa);
                    countPorcentualesIncluidos++;
                }
            }
        }

        BigDecimal baseNetaParaPorcentualesIncluidos = baseSegura.subtract(fijosIncluidos).max(BigDecimal.ZERO);
        BigDecimal denominadorIncluidos = CIEN.add(sumaTasasPorcentualesIncluidas);
        BigDecimal baseGravableComunIncluidos = denominadorIncluidos.signum() == 0
                ? BigDecimal.ZERO
                : baseNetaParaPorcentualesIncluidos.multiply(CIEN).divide(denominadorIncluidos, 8, RoundingMode.HALF_UP);

        for (Resuelto item : activos) {
            ProductoImpuesto configuracion = item.cfg();
            Impuesto impuesto = item.impuesto();
            BigDecimal tasa = item.tasa();
            BigDecimal valorRedondeado;
            BigDecimal baseGravable;

            if ("VALOR_FIJO".equalsIgnoreCase(impuesto.getTipo())) {
                BigDecimal valorUnitario = configuracion.getValorEspecifico() != null
                        ? configuracion.getValorEspecifico() : tasa;
                valorRedondeado = valorUnitario.multiply(cantidadSegura).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                if (Boolean.TRUE.equals(configuracion.getIncluidoEnPrecio())) {
                    baseGravable = baseSegura.subtract(valorRedondeado).max(BigDecimal.ZERO)
                            .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                } else {
                    baseGravable = baseSegura.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                    totalIncremental = totalIncremental.add(valorRedondeado);
                }
            } else if (Boolean.TRUE.equals(configuracion.getIncluidoEnPrecio())) {
                BigDecimal valor = denominadorIncluidos.signum() == 0
                        ? BigDecimal.ZERO
                        : baseNetaParaPorcentualesIncluidos.multiply(tasa)
                                .divide(denominadorIncluidos, 8, RoundingMode.HALF_UP);
                valorRedondeado = valor.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                if (countPorcentualesIncluidos == 1 && fijosIncluidos.signum() == 0) {
                    baseGravable = baseSegura.subtract(valorRedondeado).max(BigDecimal.ZERO)
                            .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                } else {
                    baseGravable = baseGravableComunIncluidos.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                }
            } else {
                // Los impuestos porcentuales no incluidos (ej. IVA) se liquidan sobre la base neta sin gravar
                // impuestos fijos ya incluidos en el precio (ej. IBUA incluido, Art. 513-3 E.T.).
                BigDecimal baseEfectiva = baseNetaParaPorcentualesIncluidos;
                BigDecimal valor = baseEfectiva.multiply(tasa).divide(CIEN, 8, RoundingMode.HALF_UP);
                valorRedondeado = valor.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                baseGravable = baseEfectiva.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
                totalIncremental = totalIncremental.add(valorRedondeado);
            }

            totalImpuestos = totalImpuestos.add(valorRedondeado);
            impuestos.add(new ImpuestoCalculado(impuesto, tasa, baseGravable, valorRedondeado));
        }

        return new Resultado(
                List.copyOf(impuestos),
                totalImpuestos.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                totalIncremental.setScale(MONEY_SCALE, RoundingMode.HALF_UP));
    }

    public record ImpuestoCalculado(Impuesto impuesto, BigDecimal tasa, BigDecimal base, BigDecimal valor) { }
    public record Resultado(List<ImpuestoCalculado> impuestos, BigDecimal valorTotal, BigDecimal valorIncremental) { }
}
