package com.codevision.pos.web.dto.KeyCloak;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.lang3.RandomStringUtils;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestCredentialDTO {

    private String type;
    private String value;
    private Boolean temporary;

    public void createPass() {
        this.type = "password";
        this.value = RandomStringUtils.randomAlphanumeric(10);
        this.temporary = Boolean.FALSE;
    }

}
