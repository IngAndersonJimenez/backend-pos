package com.codevision.pos.domain.client;

import com.codevision.pos.web.dto.KeyCloak.RequestCreateUserKeyCloakDTO;
import com.codevision.pos.web.dto.KeyCloak.ResponseCreateUserKeyCloakDTO;
import com.codevision.pos.web.dto.Module.RequestAssignModulesDTO;
import com.codevision.pos.web.dto.RoleAssignment.RequestAssignRoleDTO;
import com.codevision.pos.web.dto.generic.ResponseGenericDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class GenerateKeyCloakServiceImpl implements IGenerateKeyCloak {

    private final IClientKeyCloak iClientKeyCloak;

    @Override
    public ResponseCreateUserKeyCloakDTO createUser(RequestCreateUserKeyCloakDTO requestCreateUserKeyCloakDTO) {
        ResponseEntity<ResponseCreateUserKeyCloakDTO> response =
                this.iClientKeyCloak.createUser(requestCreateUserKeyCloakDTO);
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : 
                ResponseCreateUserKeyCloakDTO.builder()
                        .messageResult("Error creando usuario")
                        .idSecondUser(null)
                        .build();
    }

    @Override
    public ResponseGenericDTO assignRole(RequestAssignRoleDTO requestAssignRoleDTO) {
        ResponseEntity<ResponseGenericDTO> response =
                this.iClientKeyCloak.assignRole(requestAssignRoleDTO);
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
    }

    @Override
    public ResponseGenericDTO assignModulesToSecondUser(RequestAssignModulesDTO requestAssignModulesDTO) {
        ResponseEntity<ResponseGenericDTO> response =
                this.iClientKeyCloak.assignModulesToSecondUser(requestAssignModulesDTO);
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
    }

    @Override
    public ResponseGenericDTO getModulesBySecondUser(Integer idSecondUser) {
        ResponseEntity<ResponseGenericDTO> response =
                this.iClientKeyCloak.getModulesBySecondUser(idSecondUser);
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
    }

    @Override
    public ResponseGenericDTO getAllApplicationRoles() {
        ResponseEntity<ResponseGenericDTO> response =
                this.iClientKeyCloak.getAllApplicationRoles();
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
    }
    
    @Override
    public ResponseGenericDTO getSecondaryUsersAndModulesByAdminUser(Integer idAdminUser) {
        ResponseEntity<ResponseGenericDTO> response =
                this.iClientKeyCloak.getSecondaryUsersAndModulesByAdminUser(idAdminUser);
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
    }
    
    @Override
    public ResponseGenericDTO sendWelcomeEmailToCollaborator(String toEmail, String userName, String userEmail, String password, String tenantSchema, String collaboratorRole) {
        ResponseEntity<ResponseGenericDTO> response =
                this.iClientKeyCloak.sendWelcomeEmailToCollaborator(toEmail, userName, userEmail, password, tenantSchema, collaboratorRole);
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
    }

}
