package com.alan.Analizer.service;

import com.alan.Analizer.dto.LiveMatchResponse;
import com.alan.Analizer.entity.MatchGame;
import com.alan.Analizer.repository.MatchGameRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;

class FootballAlertServiceTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int FIXTURE_ID = 123;
    private static final String LIVE_MATCH = """
            [{"fixture":{"id":123},"teams":{"home":{"name":"Mandante"},"away":{"name":"Visitante"}},"goals":{"home":1,"away":0}}]
            """;

    @Test
    void alertsAfterFiveMinutesAndSendsFollowUpFiveMinutesLater() throws Exception {
        ApiFootballService footballService = mock(ApiFootballService.class);
        TelegramBotService telegramBotService = mock(TelegramBotService.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        when(footballService.findLiveMatches()).thenReturn(liveMatch());
        when(footballService.findLiveMatch(FIXTURE_ID)).thenReturn(matchStats(
                "10", "5", "4", "58%", "3", "2", "1", "42%"
        ));
        FootballAlertService service = service(footballService, telegramBotService, clock);

        service.monitorLiveMatches();
        verify(telegramBotService, never()).sendMessage(eq("chat-id"), contains("SUPERIORIDADE"));

        for (int minute = 0; minute < 5; minute++) {
            clock.advance(Duration.ofMinutes(1));
            service.monitorLiveMatches();
        }
        verify(telegramBotService).sendMessage(eq("chat-id"), contains("SUPERIORIDADE POR 5 MINUTOS"));

        for (int minute = 0; minute < 5; minute++) {
            clock.advance(Duration.ofMinutes(1));
            service.monitorLiveMatches();
        }
        verify(telegramBotService).sendMessage(eq("chat-id"), contains("A superioridade continua"));
    }

    @Test
    void sendsDistinctHyperDominanceAlertWhenExtremeThresholdIsMet() throws Exception {
        ApiFootballService footballService = mock(ApiFootballService.class);
        TelegramBotService telegramBotService = mock(TelegramBotService.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        when(footballService.findLiveMatches()).thenReturn(liveMatch());
        when(footballService.findLiveMatch(FIXTURE_ID)).thenReturn(matchStats(
                "10", "5", "5", "70%", "5", "2", "2", "30%"
        ));
        FootballAlertService service = service(footballService, telegramBotService, clock);

        service.monitorLiveMatches();
        for (int minute = 0; minute < 5; minute++) {
            clock.advance(Duration.ofMinutes(1));
            service.monitorLiveMatches();
        }

        verify(telegramBotService).sendMessage(eq("chat-id"), contains("SUPERIORIDADE EXTREMA"));
        verify(telegramBotService, never()).sendMessage(eq("chat-id"), contains("SUPERIORIDADE POR 5 MINUTOS"));
    }

    @Test
    void sendsBackAndForthAlertWhenBothTeamsHitTargetInFiveMinuteWindow() throws Exception {
        ApiFootballService footballService = mock(ApiFootballService.class);
        TelegramBotService telegramBotService = mock(TelegramBotService.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        when(footballService.findLiveMatches()).thenReturn(liveMatch());
        when(footballService.findLiveMatch(FIXTURE_ID))
                .thenReturn(matchStats("2", "1", "1", "50%", "2", "1", "1", "50%"))
                .thenReturn(matchStats("4", "2", "1", "50%", "4", "2", "1", "50%"));
        FootballAlertService service = service(footballService, telegramBotService, clock);

        service.monitorLiveMatches();
        clock.advance(Duration.ofMinutes(5));
        service.monitorLiveMatches();

        verify(telegramBotService).sendMessage(eq("chat-id"), contains("TROCAÇÃO DE FINALIZAÇÕES"));
        verify(telegramBotService, never()).sendMessage(eq("chat-id"), contains("SUPERIORIDADE"));
    }

    @Test
    void onlyRequestsStatisticsForLiveMatchesSelectedForToday() throws Exception {
        ApiFootballService footballService = mock(ApiFootballService.class);
        TelegramBotService telegramBotService = mock(TelegramBotService.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        when(footballService.findLiveMatches()).thenReturn(JSON.readTree("""
                [
                  {"fixture":{"id":123},"teams":{"home":{"name":"Mandante"},"away":{"name":"Visitante"}}},
                  {"fixture":{"id":456},"teams":{"home":{"name":"Outro Mandante"},"away":{"name":"Outro Visitante"}}}
                ]
                """));
        when(footballService.findLiveMatch(FIXTURE_ID)).thenReturn(matchStats(
                "10", "5", "4", "58%", "3", "2", "1", "42%"
        ));
        FootballAlertService service = service(footballService, telegramBotService, clock);

        service.monitorLiveMatches();

        verify(footballService).findLiveMatch(FIXTURE_ID);
        verify(footballService, never()).findLiveMatch(456);
    }

    @Test
    void doesNotQueryLiveFixturesWhenNoMatchIsSelectedForToday() {
        ApiFootballService footballService = mock(ApiFootballService.class);
        TelegramBotService telegramBotService = mock(TelegramBotService.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        FootballAlertService service = service(
                footballService,
                telegramBotService,
                List.of(),
                clock
        );

        service.monitorLiveMatches();

        verify(footballService, never()).findLiveMatches();
    }

    private FootballAlertService service(
            ApiFootballService footballService,
            TelegramBotService telegramBotService,
            Clock clock
    ) {
        MatchGame selectedGame = new MatchGame();
        selectedGame.setEquipeMandante("Mandante");
        selectedGame.setEquipeVisitante("Visitante");
        return service(footballService, telegramBotService, List.of(selectedGame), clock);
    }

    private FootballAlertService service(
            ApiFootballService footballService,
            TelegramBotService telegramBotService,
            List<MatchGame> selectedGames,
            Clock clock
    ) {
        MatchGameRepository matchGameRepository = mock(MatchGameRepository.class);
        when(matchGameRepository.findAllByDataMatchGame(LocalDate.now(clock)))
                .thenReturn(selectedGames);
        return new FootballAlertService(
                footballService,
                telegramBotService,
                matchGameRepository,
                "bot-token",
                "chat-id",
                "api-key",
                Duration.ofMinutes(1).toMillis(),
                clock
        );
    }

    private JsonNode liveMatch() throws Exception {
        return JSON.readTree(LIVE_MATCH);
    }

    private LiveMatchResponse matchStats(
            String homeShots,
            String homeShotsOnTarget,
            String homeInsideArea,
            String homePossession,
            String awayShots,
            String awayShotsOnTarget,
            String awayInsideArea,
            String awayPossession
    ) {
        return new LiveMatchResponse(
                "Mandante",
                "Visitante",
                "Liga",
                60,
                homeShots,
                homeShotsOnTarget,
                homeInsideArea,
                "2",
                homePossession,
                "100",
                awayShots,
                awayShotsOnTarget,
                awayInsideArea,
                "1",
                awayPossession,
                "80"
        );
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }
    }
}
