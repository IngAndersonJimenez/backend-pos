package com.codevision.pos.domain.service.dto.organizacion;

import java.time.LocalDate;

public record NumeracionDocumentoResponse(
        Long id,
        Long sucursalId,
        String sucursalCodigo,
        String sucursalNombre,
        String tipoDocumento,
        String prefijo,
        Long numeroInicial,
        Long numeroFinal,
        Long consecutivoActual,
        long proximoConsecutivo,
        Long disponibles,
        String resolucion,
        LocalDate fechaInicioVigencia,
        LocalDate fechaFinVigencia,
        boolean vigente,
        boolean activo
) { }
