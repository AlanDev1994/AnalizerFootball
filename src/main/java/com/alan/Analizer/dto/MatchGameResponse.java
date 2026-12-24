package com.alan.Analizer.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record MatchGameResponse(
        Integer idMatchGame,
        String equipeMandante,
        String equipeVisitante,
        LocalDate dataMatchGame,
        LocalTime horaMatchGame,
        Integer idSelection
) {
}
