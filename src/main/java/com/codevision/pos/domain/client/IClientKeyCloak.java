package com.codevision.pos.domain.client;

import com.codevision.pos.web.dto.KeyCloak.RequestCreateUserKeyCloakDTO;
import com.codevision.pos.web.dto.KeyCloak.ResponseCreateUserKeyCloakDTO;
import com.codevision.pos.web.dto.Module.RequestAssignModulesDTO;
import com.codevision.pos.web.dto.RoleAssignment.RequestAssignRoleDTO;
import com.codevision.pos.web.dto.generic.ResponseGenericDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "keycloak-service", url = "${keycloak.service-url}")
public interface IClientKeyCloak {

    @PostMapping("/api/create-user")
    ResponseEntity<ResponseCreateUserKeyCloakDTO> createUser(
            @RequestBody RequestCreateUserKeyCloakDTO requestCreateUserKeyCloakDTO);

    @PostMapping("/api/assign-role")
    ResponseEntity<ResponseGenericDTO> assignRole(
            @RequestBody RequestAssignRoleDTO requestAssignRoleDTO);

    @PostMapping("/api/assign-modules-to-second-user")
    ResponseEntity<ResponseGenericDTO> assignModulesToSecondUser(
            @RequestBody RequestAssignModulesDTO requestAssignModulesDTO);

    @GetMapping("/api/modules-by-second-user/{idSecondUser}")
    ResponseEntity<ResponseGenericDTO> getModulesBySecondUser(
            @PathVariable Integer idSecondUser);

    @GetMapping("/api/application-roles/all")
    ResponseEntity<ResponseGenericDTO> getAllApplicationRoles();
    
    @GetMapping("/api/secondary-users-modules/admin/{idAdminUser}")
    ResponseEntity<ResponseGenericDTO> getSecondaryUsersAndModulesByAdminUser(
            @PathVariable Integer idAdminUser);
    
    @PostMapping("/api/welcome-collaborator")
    ResponseEntity<ResponseGenericDTO> sendWelcomeEmailToCollaborator(
            @RequestParam String toEmail,
            @RequestParam String userName,
            @RequestParam String userEmail,
            @RequestParam String password,
            @RequestParam String tenantSchema,
            @RequestParam String collaboratorRole);

}
