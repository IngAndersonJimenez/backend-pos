package com.codevision.pos.domain.service.dto.proveedor;

import java.util.List;

public record AprenderHomologacionesXmlRequest(
        List<HomologacionXmlItemRequest> items) {
}
