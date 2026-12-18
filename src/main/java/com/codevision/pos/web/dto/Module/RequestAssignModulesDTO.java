package com.codevision.pos.web.dto.Module;

import lombok.Data;

import java.util.List;

@Data
public class RequestAssignModulesDTO {
    private Integer idPrimarySecondaryRole;
    private List<Integer> moduleIds;
    private Boolean active;
}