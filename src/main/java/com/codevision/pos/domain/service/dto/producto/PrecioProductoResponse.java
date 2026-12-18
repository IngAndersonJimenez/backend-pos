package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PrecioProductoResponse(Long id, Long productoId, BigDecimal precioVenta,
                                     BigDecimal precioCompraReferencia, LocalDateTime fechaInicio,
                                     LocalDateTime fechaFin, String motivo, Long usuarioId) { }
