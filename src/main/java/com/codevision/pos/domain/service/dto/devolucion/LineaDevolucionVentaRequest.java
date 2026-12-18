package com.codevision.pos.domain.service.dto.devolucion;

import java.math.BigDecimal;

public record LineaDevolucionVentaRequest(Long detalleVentaId, BigDecimal cantidad, BigDecimal valorUnitario,
                                          BigDecimal valorTotal, Boolean reintegrarInventario, String estadoProducto) { }
