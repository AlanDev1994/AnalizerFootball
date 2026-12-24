package com.alan.Analizer.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record MatchSelectionRequest(
        @NotNull LocalDate dataSelection
) {
}
