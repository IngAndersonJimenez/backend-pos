package com.codevision.pos.web.dto.Module;

import lombok.Data;

import java.util.List;

@Data
public class ResponseModulesDTO {
    private List<ModuleDTO> modules;
    private String message;
    private Integer totalModules;
}