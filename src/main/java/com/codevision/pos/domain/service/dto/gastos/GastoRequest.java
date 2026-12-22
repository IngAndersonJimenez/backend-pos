package com.codevision.pos.domain.service.dto.gastos;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GastoRequest(
        Long sucursalId,
        Long categoriaGastoId,
        Long medioPagoId,
        Long proveedorId,
        LocalDate fechaGasto,
        String concepto,
        String beneficiario,
        String numeroSoporte,
        BigDecimal monto,
        String origenFondos,
        Long cajaSesionId,
        String observacion
) { }
