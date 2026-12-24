package com.alan.Analizer.dto;

public record ApiFootballAuthenticationResponse(
        boolean authenticated,
        String message
) {
}
