package com.codevision.pos.web.dto.RoleAssignment;

import lombok.Data;

@Data
public class RequestAssignRoleDTO {
    private Integer idUser;
    private Integer idSecondUser;
    private Integer idApplicationRole;
    private Boolean active;
}