package com.codevision.pos.domain.service.dto.organizacion;

import java.time.LocalDate;

public record NumeracionDocumentoRequest(
        Long sucursalId,
        String tipoDocumento,
        String prefijo,
        Long numeroInicial,
        Long numeroFinal,
        Long consecutivoActual,
        String resolucion,
        LocalDate fechaInicioVigencia,
        LocalDate fechaFinVigencia,
        Boolean activo
) { }
