package com.alan.Analizer.dto;

public record LiveMatchResponse(
        String equipeMandante,
        String equipeVisitante,
        String competicao,
        Integer minutoJogo,
        String posseBolaMandante,
        String posseBolaVisitante
) {
}
