package com.codevision.pos.domain.service.dto.caja;

import java.math.BigDecimal;

public record AperturaCajaRequest(Long cajaId, BigDecimal saldoInicial) { }
