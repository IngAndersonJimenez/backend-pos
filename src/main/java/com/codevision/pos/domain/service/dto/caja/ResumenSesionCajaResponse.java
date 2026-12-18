package com.codevision.pos.domain.service.dto.caja;

import java.math.BigDecimal;
import java.util.List;

public record ResumenSesionCajaResponse(
        Long sesionId,
        BigDecimal saldoInicial,
        BigDecimal efectivoEsperado,
        BigDecimal totalVentasPagadas,
        long cantidadVentasPagadas,
        List<ResumenMedioPagoResponse> pagosPorMedio) {
}
