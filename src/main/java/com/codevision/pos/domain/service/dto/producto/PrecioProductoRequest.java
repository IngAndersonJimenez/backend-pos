package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record PrecioProductoRequest(BigDecimal precioVenta, BigDecimal precioCompraReferencia, String motivo) { }
