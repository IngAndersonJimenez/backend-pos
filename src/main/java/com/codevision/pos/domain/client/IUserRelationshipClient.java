package com.codevision.pos.domain.client;

import com.codevision.pos.web.dto.generic.ResponseGenericDTO;
import com.codevision.pos.web.dto.userRelationship.UserRelationshipDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "keycloak-user-relationship-service", url = "${keycloak.service-url}")
public interface IUserRelationshipClient {

    @PostMapping("/api/user-relationships/create")
    ResponseEntity<ResponseGenericDTO> createUserRelationship(
            @RequestBody UserRelationshipDTO userRelationshipDTO);
}