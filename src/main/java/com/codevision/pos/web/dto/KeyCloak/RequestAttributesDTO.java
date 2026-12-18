package com.codevision.pos.web.dto.KeyCloak;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestAttributesDTO {

    private String schema;
    private String identifier;

}
