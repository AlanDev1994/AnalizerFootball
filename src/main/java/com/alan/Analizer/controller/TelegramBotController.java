package com.alan.Analizer.controller;

import com.alan.Analizer.dto.TelegramMessageRequest;
import com.alan.Analizer.dto.TelegramMessageResponse;
import com.alan.Analizer.service.TelegramBotService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/telegram")
public class TelegramBotController {

    private final TelegramBotService telegramBotService;

    public TelegramBotController(TelegramBotService telegramBotService) {
        this.telegramBotService = telegramBotService;
    }

    @PostMapping("/messages")
    public TelegramMessageResponse sendMessage(@Valid @RequestBody TelegramMessageRequest request) {
        return telegramBotService.sendMessage(request.chatId(), request.text());
    }
}
