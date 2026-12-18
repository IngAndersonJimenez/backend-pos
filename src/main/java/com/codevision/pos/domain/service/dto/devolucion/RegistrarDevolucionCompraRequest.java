package com.codevision.pos.domain.service.dto.devolucion;

import java.util.List;

public record RegistrarDevolucionCompraRequest(Long facturaCompraId, String motivo,
                                                List<LineaDevolucionCompraRequest> lineas) { }
