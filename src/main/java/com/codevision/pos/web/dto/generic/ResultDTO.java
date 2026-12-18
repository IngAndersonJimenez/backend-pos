package com.codevision.pos.web.dto.generic;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Data
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PUBLIC)
@NoArgsConstructor(access = AccessLevel.PUBLIC)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResultDTO {

    private Integer resultCode;

    private String resultMessage;

    public ResultDTO(int resultCode) {
        this.resultCode = resultCode;
        if (resultCode == 1) {
            this.resultMessage = "Process executed";
        } else if (resultCode == 2) {
            this.resultMessage = "Object not exists";
        } else if (resultCode == 3) {
            this.resultMessage = "Process executed with error";
        }
    }

}
