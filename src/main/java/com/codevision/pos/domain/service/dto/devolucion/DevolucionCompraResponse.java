package com.codevision.pos.domain.service.dto.devolucion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DevolucionCompraResponse(Long id, Long facturaCompraId, String numeroFactura, String proveedor,
                                       LocalDateTime fecha, String motivo,
                                       BigDecimal valorTotal, String estado, Long usuarioId,
                                       List<LineaResponse> lineas) {
    public record LineaResponse(Long id, Long detalleCompraId, String sku, String descripcion,
                                BigDecimal cantidad, BigDecimal costoUnitario,
                                BigDecimal valorTotal) { }
}
