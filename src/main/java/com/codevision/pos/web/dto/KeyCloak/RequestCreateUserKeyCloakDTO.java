package com.codevision.pos.web.dto.KeyCloak;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestCreateUserKeyCloakDTO {

    private String username;
    private String email;
    private Boolean enabled;
    private String firstName;
    private String lastName;
    private Boolean emailVerified;
    private RequestAttributesDTO attributes;
    private List<RequestCredentialDTO> credentials;
    private Boolean createSecondUser;

}
