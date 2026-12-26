package com.alan.Analizer.dto;

public record TelegramMessageResponse(
        boolean enviado,
        Long messageId,
        String chatId
) {
}
