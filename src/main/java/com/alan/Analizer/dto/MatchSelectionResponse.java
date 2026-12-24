package com.alan.Analizer.dto;

import java.time.LocalDate;

public record MatchSelectionResponse(
        Integer idSelection,
        LocalDate dataSelection
) {
}
