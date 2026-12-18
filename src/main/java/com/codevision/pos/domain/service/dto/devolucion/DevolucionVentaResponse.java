package com.codevision.pos.domain.service.dto.devolucion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DevolucionVentaResponse(Long id, Long facturaVentaId, String consecutivoFactura,
                                      LocalDateTime fecha, String motivo,
                                      BigDecimal valorTotal, String estado, Long usuarioId,
                                      List<LineaResponse> lineas) {
    public record LineaResponse(Long id, Long detalleVentaId, String sku, String descripcion,
                                BigDecimal cantidad, BigDecimal valorUnitario,
                                BigDecimal valorTotal, boolean reintegrarInventario, String estadoProducto) { }
}
