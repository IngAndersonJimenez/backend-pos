package com.codevision.pos.domain.service.dto.promocion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PromocionRequest(Long empresaId, String nombre, String descripcion, String tipo,
                               BigDecimal valor, LocalDateTime fechaInicio, LocalDateTime fechaFin,
                               List<Long> productoIds) { }
