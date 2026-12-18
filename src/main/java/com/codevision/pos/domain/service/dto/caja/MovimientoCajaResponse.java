package com.codevision.pos.domain.service.dto.caja;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MovimientoCajaResponse(Long id, Long sesionId, String tipo, String concepto, BigDecimal valor,
                                     String naturaleza, String referencia, String documentoTipo,
                                     Long documentoId, LocalDateTime fecha) { }
