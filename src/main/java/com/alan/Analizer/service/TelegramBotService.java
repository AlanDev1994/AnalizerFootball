package com.alan.Analizer.service;

import com.alan.Analizer.dto.TelegramMessageResponse;
import com.alan.Analizer.exception.TelegramBotException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class TelegramBotService {

    private static final Logger log = LoggerFactory.getLogger(TelegramBotService.class);
    private static final int MAX_MESSAGE_LENGTH = 4096;

    private final RestClient telegramRestClient;
    private final String botToken;
    private final int pollingTimeoutSeconds;
    private final AtomicLong nextUpdateOffset = new AtomicLong();

    public TelegramBotService(
            @Value("${telegram.api-base-url}") String apiBaseUrl,
            @Value("${telegram.bot-token:}") String botToken,
            @Value("${telegram.polling-timeout-seconds:20}") int pollingTimeoutSeconds
    ) {
        this.telegramRestClient = RestClient.builder().baseUrl(apiBaseUrl).build();
        this.botToken = botToken;
        this.pollingTimeoutSeconds = pollingTimeoutSeconds;
    }

    public TelegramMessageResponse sendMessage(String chatId, String text) {
        if (botToken == null || botToken.isBlank()) {
            throw new TelegramBotException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Configure TELEGRAM_BOT_TOKEN no arquivo .env."
            );
        }

        JsonNode response;
        try {
            response = telegramRestClient.post()
                    .uri("/bot{token}/sendMessage", botToken)
                    .body(Map.of("chat_id", chatId, "text", text))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException exception) {
            throw new TelegramBotException(
                    HttpStatus.BAD_GATEWAY,
                    "Falha ao enviar mensagem pela API do Telegram.",
                    exception
            );
        }

        if (response == null || !response.path("ok").asBoolean(false)) {
            throw new TelegramBotException(
                    HttpStatus.BAD_GATEWAY,
                    "A API do Telegram não confirmou o envio da mensagem."
            );
        }

        JsonNode result = response.path("result");
        return new TelegramMessageResponse(
                true,
                nullableLong(result.path("message_id")),
                result.path("chat").path("id").asText(chatId)
        );
    }

    @Scheduled(fixedDelayString = "${telegram.polling-delay-ms:1000}")
    public void pollUpdates() {
        if (botToken == null || botToken.isBlank()) {
            return;
        }

        JsonNode response;
        try {
            response = telegramRestClient.get()
                    .uri(
                            "/bot{token}/getUpdates?offset={offset}&timeout={timeout}",
                            botToken,
                            nextUpdateOffset.get(),
                            pollingTimeoutSeconds
                    )
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException exception) {
            log.warn("Falha ao consultar atualizações do Telegram: {}", exception.getClass().getSimpleName());
            return;
        }

        if (response == null || !response.path("ok").asBoolean(false)) {
            log.warn("A API do Telegram não retornou atualizações válidas.");
            return;
        }

        JsonNode updates = response.path("result");
        if (!updates.isArray()) {
            log.error("Resposta de atualizações do Telegram em formato inesperado.");
            return;
        }

        for (JsonNode update : updates) {
            JsonNode updateId = update.path("update_id");
            if (updateId.isMissingNode() || updateId.isNull()) {
                log.warn("Atualização do Telegram sem identificador; atualização ignorada.");
                continue;
            }
            nextUpdateOffset.set(updateId.asLong() + 1);
            respondToMessage(update.path("message"));
        }
    }

    private void respondToMessage(JsonNode message) {
        JsonNode textNode = message.path("text");
        JsonNode chatIdNode = message.path("chat").path("id");
        if (!textNode.isTextual() || !chatIdNode.isValueNode()) {
            return;
        }

        String text = textNode.asText();
        String chatId = chatIdNode.asText();
        if (text.isBlank() || chatId.isBlank() || message.path("from").path("is_bot").asBoolean(false)) {
            return;
        }

        String reply = createReply(text);
        try {
            sendMessage(chatId, reply);
        } catch (TelegramBotException exception) {
            log.warn("Não foi possível responder à mensagem recebida: {}", exception.getMessage());
        }
    }

    private String createReply(String text) {
        String command = text.stripLeading().split("\\s+", 2)[0];
        return switch (command) {
            case "/start" -> "Olá! Sou o bot do Analizer. Envie uma mensagem e eu responderei.";
            case "/help" -> "Envie uma mensagem de texto para receber uma resposta.";
            default -> {
                String prefix = "Recebi sua mensagem: ";
                int maxTextLength = MAX_MESSAGE_LENGTH - prefix.length();
                yield prefix + (text.length() > maxTextLength ? text.substring(0, maxTextLength) : text);
            }
        };
    }

    private Long nullableLong(JsonNode node) {
        return node.isMissingNode() || node.isNull() ? null : node.asLong();
    }
}
