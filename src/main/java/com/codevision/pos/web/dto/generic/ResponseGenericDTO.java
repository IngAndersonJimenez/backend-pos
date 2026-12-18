package com.codevision.pos.web.dto.generic;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ResponseGenericDTO {
    private ResultDTO resultDTO;
    private Object resultGeneric;
}
