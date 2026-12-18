package com.codevision.pos.domain.client;

import com.codevision.pos.web.dto.KeyCloak.RequestCreateUserKeyCloakDTO;
import com.codevision.pos.web.dto.KeyCloak.ResponseCreateUserKeyCloakDTO;
import com.codevision.pos.web.dto.Module.RequestAssignModulesDTO;
import com.codevision.pos.web.dto.RoleAssignment.RequestAssignRoleDTO;
import com.codevision.pos.web.dto.generic.ResponseGenericDTO;

public interface IGenerateKeyCloak {

    ResponseCreateUserKeyCloakDTO createUser(RequestCreateUserKeyCloakDTO requestCreateUserKeyCloakDTO);

    ResponseGenericDTO assignRole(RequestAssignRoleDTO requestAssignRoleDTO);

    ResponseGenericDTO assignModulesToSecondUser(RequestAssignModulesDTO requestAssignModulesDTO);

    ResponseGenericDTO getModulesBySecondUser(Integer idSecondUser);

    ResponseGenericDTO getAllApplicationRoles();

    ResponseGenericDTO getSecondaryUsersAndModulesByAdminUser(Integer idAdminUser);

    ResponseGenericDTO sendWelcomeEmailToCollaborator(String toEmail, String userName, String userEmail, String password, String tenantSchema, String collaboratorRole);

}
