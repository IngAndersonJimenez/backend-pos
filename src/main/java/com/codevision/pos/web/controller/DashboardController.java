package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.DashboardService;
import com.codevision.pos.domain.service.dto.dashboard.DashboardResumenResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
    private final DashboardService dashboardService;
    private final AuthenticatedActor actor;

    public DashboardController(DashboardService dashboardService, AuthenticatedActor actor) {
        this.dashboardService = dashboardService;
        this.actor = actor;
    }

    @GetMapping("/resumen")
    public DashboardResumenResponse resumen(@RequestParam(defaultValue = "7") Integer dias,
                                            @AuthenticationPrincipal Jwt jwt) {
        return dashboardService.resumen(dias, actor.userId(jwt));
    }
}
