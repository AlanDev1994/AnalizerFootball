package com.alan.Analizer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record MatchGameRequest(
        @NotBlank @Size(max = 100) String equipeMandante,
        @NotBlank @Size(max = 100) String equipeVisitante,
        @NotNull LocalDate dataMatchGame,
        @NotNull LocalTime horaMatchGame,
        @NotNull Integer idSelection
) {
}
