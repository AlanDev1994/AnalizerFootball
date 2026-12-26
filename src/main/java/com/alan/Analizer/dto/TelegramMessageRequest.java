package com.alan.Analizer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TelegramMessageRequest(
        @NotBlank String chatId,
        @NotBlank @Size(max = 4096) String text
) {
}
