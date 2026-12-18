package com.codevision.pos.domain.client;

import com.codevision.pos.web.dto.generic.ResponseGenericDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "keycloak-consecutive-service", url = "${keycloak.service-url}")
public interface IConsecutiveManagementClient {

    @GetMapping("/api/consecutive-management/next-consecutive/{origin}")
    ResponseEntity<ResponseGenericDTO> getNextConsecutive(@PathVariable String origin);

}