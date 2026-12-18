package com.codevision.pos.domain.service.dto.caja;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CajaSesionResponse(Long id, Long cajaId, String codigoCaja, Long sucursalId, String estado,
                                 LocalDateTime apertura, LocalDateTime cierre, BigDecimal saldoInicial,
                                 BigDecimal efectivoEsperado, BigDecimal efectivoContado, BigDecimal diferencia,
                                 boolean requiereCierreAnterior) { }
