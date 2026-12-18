package com.codevision.pos.web.dto.Module;

import lombok.Data;

@Data
public class ModuleDTO {
    private Integer idModule;
    private String name;
    private String description;
    private Boolean active;
}