package com.alan.Analizer.service;

import com.alan.Analizer.dto.ApiFootballAuthenticationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@Service
public class ApiFootballService {

    private static final Logger log = LoggerFactory.getLogger(ApiFootballService.class);

    private final RestClient apiFootballRestClient;
    private final String apiKey;

    public ApiFootballService(
            RestClient apiFootballRestClient,
            @Value("${api-football.api-key:}") String apiKey
    ) {
        this.apiFootballRestClient = apiFootballRestClient;
        this.apiKey = apiKey;
    }

    public ApiFootballAuthenticationResponse checkAuthentication() {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Chave da API-Football não configurada");
            return new ApiFootballAuthenticationResponse(
                    false,
                    "Configure API_FOOTBALL_API_KEY no arquivo .env."
            );
        }

        log.info("Validando autenticação com a API-Football");
        JsonNode response = apiFootballRestClient.get()
                .uri("/status")
                .retrieve()
                .body(JsonNode.class);

        if (response == null) {
            log.warn("API-Football retornou uma resposta vazia ao validar autenticação");
            return new ApiFootballAuthenticationResponse(false, "A API-Football retornou uma resposta vazia.");
        }

        JsonNode errors = response.path("errors");
        if (!errors.isMissingNode() && !errors.isNull() && !errors.isEmpty()) {
            log.warn("API-Football rejeitou a autenticação; consulte as credenciais e a assinatura da conta");
            return new ApiFootballAuthenticationResponse(false, "A API-Football rejeitou a chave ou a assinatura.");
        }

        log.info("Autenticação com a API-Football validada com sucesso");
        return new ApiFootballAuthenticationResponse(true, "Autenticação válida.");
    }
}
