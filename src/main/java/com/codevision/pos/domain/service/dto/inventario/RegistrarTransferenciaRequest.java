package com.codevision.pos.domain.service.dto.inventario;

import java.util.List;

public record RegistrarTransferenciaRequest(Long bodegaOrigenId, Long bodegaDestinoId,
                                            String observacion, List<LineaTransferenciaRequest> lineas) { }
