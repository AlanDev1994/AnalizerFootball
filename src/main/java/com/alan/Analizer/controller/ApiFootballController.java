package com.alan.Analizer.controller;

import com.alan.Analizer.dto.ApiFootballAuthenticationResponse;
import com.alan.Analizer.service.ApiFootballService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/football")
public class ApiFootballController {

    private final ApiFootballService apiFootballService;

    public ApiFootballController(ApiFootballService apiFootballService) {
        this.apiFootballService = apiFootballService;
    }

    @GetMapping("/auth/status")
    public ApiFootballAuthenticationResponse checkAuthentication() {
        return apiFootballService.checkAuthentication();
    }
}
