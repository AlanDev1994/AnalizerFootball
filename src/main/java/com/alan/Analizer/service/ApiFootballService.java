package com.alan.Analizer.service;

import com.alan.Analizer.dto.ApiFootballAuthenticationResponse;
import com.alan.Analizer.dto.LiveMatchResponse;
import com.alan.Analizer.exception.ApiFootballException;
import com.alan.Analizer.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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
        JsonNode response = requestRaw("/status");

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

    public JsonNode findLiveMatches() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiFootballException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Configure API_FOOTBALL_API_KEY no arquivo .env."
            );
        }

        log.info("Consultando jogos ao vivo na API-Football");
        JsonNode response = request("/fixtures?live=all");
        JsonNode matches = response.path("response");
        if (!matches.isArray()) {
            log.error("Resposta da API-Football não contém uma lista de jogos");
            throw new ApiFootballException(HttpStatus.BAD_GATEWAY, "Formato de resposta inesperado da API-Football.");
        }

        log.info("Consulta de jogos ao vivo concluída: {} jogo(s)", matches.size());
        return matches;
    }

    public JsonNode findFixturesByDate(LocalDate date, String timezone) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiFootballException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Configure API_FOOTBALL_API_KEY no arquivo .env."
            );
        }
        if (date == null || timezone == null || timezone.isBlank()) {
            throw new ApiFootballException(
                    HttpStatus.BAD_REQUEST,
                    "Informe uma data e um fuso horário válidos para consultar os jogos."
            );
        }

        String path = UriComponentsBuilder.fromPath("/fixtures")
                .queryParam("date", date)
                .queryParam("timezone", timezone)
                .build()
                .encode()
                .toUriString();
        log.info("Consultando jogos de {} na API-Football (fuso {})", date, timezone);
        JsonNode response = request(path);
        JsonNode matches = response.path("response");
        if (!matches.isArray()) {
            log.error("Resposta da API-Football não contém uma lista de jogos para {}", date);
            throw new ApiFootballException(HttpStatus.BAD_GATEWAY, "Formato de resposta inesperado da API-Football.");
        }

        log.info("Consulta de jogos de {} concluída: {} jogo(s)", date, matches.size());
        return matches;
    }

    public List<LiveMatchResponse> findMatchesByIds(List<Integer> fixtureIds) {
        if (fixtureIds == null || fixtureIds.isEmpty()
                || fixtureIds.size() > 20
                || fixtureIds.stream().anyMatch(id -> id == null || id < 1)) {
            throw new ApiFootballException(
                    HttpStatus.BAD_REQUEST,
                    "Informe de 1 a 20 IDs de partidas positivos."
            );
        }

        List<Integer> distinctFixtureIds = fixtureIds.stream().distinct().toList();
        log.info("Consultando {} partida(s) por ID na API-Football", distinctFixtureIds.size());
        List<LiveMatchResponse> results = new ArrayList<>();
        for (Integer fixtureId : distinctFixtureIds) {
            results.add(findLiveMatch(fixtureId));
        }

        log.info("Consulta por IDs concluída: {} partida(s) retornada(s)", results.size());
        return List.copyOf(results);
    }

    public LiveMatchResponse findLiveMatch(Integer fixtureId) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiFootballException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Configure API_FOOTBALL_API_KEY no arquivo .env."
            );
        }
        if (fixtureId == null || fixtureId < 1) {
            throw new ApiFootballException(HttpStatus.BAD_REQUEST, "O ID da partida deve ser positivo.");
        }

        log.info("Consultando partida id={} na API-Football", fixtureId);
        JsonNode response = request("/fixtures?id=" + fixtureId);
        JsonNode matches = response.path("response");
        if (!matches.isArray()) {
            throw new ApiFootballException(
                    HttpStatus.BAD_GATEWAY,
                    "Formato de resposta inesperado da API-Football."
            );
        }
        if (matches.isEmpty()) {
            throw new ResourceNotFoundException("Partida não encontrada na API-Football: " + fixtureId);
        }

        JsonNode match = matches.get(0);
        JsonNode statistics = request("/fixtures/statistics?fixture=" + fixtureId).path("response");
        return toLiveMatchResponse(match, statistics);
    }

    private JsonNode request(String path) {
        JsonNode response = requestRaw(path);
        if (response == null) {
            throw new ApiFootballException(
                    HttpStatus.BAD_GATEWAY,
                    "A API-Football retornou uma resposta vazia."
            );
        }
        JsonNode errors = response.path("errors");
        if (!errors.isMissingNode() && !errors.isNull() && !errors.isEmpty()) {
            log.warn("API-Football retornou erro para {}: {}", path, errors);
            throw new ApiFootballException(
                    HttpStatus.BAD_GATEWAY,
                    "A API-Football rejeitou a consulta solicitada."
            );
        }
        return response;
    }

    private JsonNode requestRaw(String path) {
        try {
            return apiFootballRestClient.get()
                    .uri(path)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            String responseBody = exception.getResponseBodyAsString();
            if (responseBody.length() > 500) {
                responseBody = responseBody.substring(0, 500);
            }
            log.warn(
                    "API-Football respondeu HTTP {} para {}. Resposta: {}",
                    exception.getStatusCode().value(),
                    path,
                    responseBody
            );
            throw new ApiFootballException(
                    HttpStatus.BAD_GATEWAY,
                    "A API-Football respondeu HTTP " + exception.getStatusCode().value()
                            + " ao consultar " + path + ".",
                    exception
            );
        } catch (RestClientException exception) {
            log.error(
                    "Falha de comunicação com a API-Football ao consultar {}: {}",
                    path,
                    exception.getMessage(),
                    exception
            );
            throw new ApiFootballException(
                    HttpStatus.BAD_GATEWAY,
                    "Falha de comunicação com a API-Football ao consultar " + path + ".",
                    exception
            );
        }
    }

    private LiveMatchResponse toLiveMatchResponse(JsonNode match, JsonNode statistics) {
        JsonNode fixture = match.path("fixture");
        JsonNode home = match.path("teams").path("home");
        JsonNode away = match.path("teams").path("away");

        return new LiveMatchResponse(
                textOrNull(home.path("name")),
                textOrNull(away.path("name")),
                textOrNull(match.path("league").path("name")),
                nullableInt(fixture.path("status").path("elapsed")),
                findStatistic(statistics, home.path("id").asInt(-1), "Total Shots"),
                findStatistic(statistics, home.path("id").asInt(-1), "Shots on Goal"),
                findStatistic(statistics, home.path("id").asInt(-1), "Shots insidebox"),
                findStatistic(statistics, home.path("id").asInt(-1), "Corner Kicks"),
                findBallPossession(statistics, home.path("id").asInt(-1)),
                findStatistic(statistics, home.path("id").asInt(-1), "Passes accurate"),
                findStatistic(statistics, away.path("id").asInt(-1), "Total Shots"),
                findStatistic(statistics, away.path("id").asInt(-1), "Shots on Goal"),
                findStatistic(statistics, away.path("id").asInt(-1), "Shots insidebox"),
                findStatistic(statistics, away.path("id").asInt(-1), "Corner Kicks"),
                findBallPossession(statistics, away.path("id").asInt(-1)),
                findStatistic(statistics, away.path("id").asInt(-1), "Passes accurate")
        );
    }

    private String findBallPossession(JsonNode statistics, int teamId) {
        return findStatistic(statistics, teamId, "Ball Possession");
    }

    private String findStatistic(JsonNode statistics, int teamId, String statisticType) {
        if (!statistics.isArray()) {
            throw new ApiFootballException(
                    HttpStatus.BAD_GATEWAY,
                    "Formato de estatísticas inesperado da API-Football."
            );
        }

        for (JsonNode teamStatistics : statistics) {
            if (teamStatistics.path("team").path("id").asInt(-1) != teamId) {
                continue;
            }

            JsonNode teamStats = teamStatistics.path("statistics");
            if (!teamStats.isArray()) {
                continue;
            }
            for (JsonNode statistic : teamStats) {
                if (statisticType.equals(statistic.path("type").asText())) {
                    return textOrNull(statistic.path("value"));
                }
            }
        }
        return null;
    }

    private String textOrNull(JsonNode node) {
        return node.isMissingNode() || node.isNull() ? null : node.asText();
    }

    private Integer nullableInt(JsonNode node) {
        return node.isMissingNode() || node.isNull() ? null : node.asInt();
    }
}
