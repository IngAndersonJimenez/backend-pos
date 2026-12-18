package com.codevision.pos.web.dto.KeyCloak;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Builder
public class ResponseCreateUserKeyCloakDTO {

    private String messageResult;
    private Integer idSecondUser;

}