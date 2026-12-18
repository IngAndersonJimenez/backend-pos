package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;

public record LineaTransferenciaRequest(Long productoId, BigDecimal cantidadSolicitada) { }
