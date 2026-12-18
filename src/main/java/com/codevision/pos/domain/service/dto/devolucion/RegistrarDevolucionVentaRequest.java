package com.codevision.pos.domain.service.dto.devolucion;

import java.util.List;

public record RegistrarDevolucionVentaRequest(Long facturaVentaId, String motivo,
                                               List<LineaDevolucionVentaRequest> lineas) { }
