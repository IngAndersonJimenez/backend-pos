package com.codevision.pos.domain.service.dto.gastos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record GastoResponse(
        Long id,
        Long empresaId,
        Long sucursalId,
        String sucursalNombre,
        Long categoriaGastoId,
        String categoriaCodigo,
        String categoriaNombre,
        Long medioPagoId,
        String medioPagoDescripcion,
        Long proveedorId,
        String proveedorNombre,
        Long cajaSesionId,
        String cajaSesionEstado,
        Long cajaMovimientoId,
        LocalDate fechaGasto,
        String concepto,
        String beneficiario,
        String numeroSoporte,
        BigDecimal monto,
        String origenFondos,
        String estado,
        String observacion,
        String motivoAnulacion,
        Long usuarioId,
        String usuarioNombre,
        LocalDateTime creadoEn,
        LocalDateTime actualizadoEn,
        LocalDateTime anuladoEn
) { }
