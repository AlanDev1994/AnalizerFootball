package com.alan.Analizer.service;

import com.alan.Analizer.entity.MatchGame;
import com.alan.Analizer.entity.MatchSelection;
import com.alan.Analizer.repository.MatchGameRepository;
import com.alan.Analizer.repository.MatchSelectionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchGameRegistrationServiceTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);
    private static final String FIXTURES = """
            [
              {
                "fixture":{"id":1001,"date":"2026-12-28T20:30:00-03:00"},
                "league":{"id":39,"name":"Premier League"},
                "teams":{"home":{"name":"Arsenal"},"away":{"name":"Chelsea"}}
              },
              {
                "fixture":{"id":1002,"date":"2026-12-28T21:00:00-03:00"},
                "league":{"id":999,"name":"Outra Liga"},
                "teams":{"home":{"name":"Time A"},"away":{"name":"Time B"}}
              }
            ]
            """;

    @Test
    void registersOnlySupportedGamesAndDoesNotDuplicateOnRepeatedRuns() throws Exception {
        ApiFootballService apiFootballService = mock(ApiFootballService.class);
        MatchSelectionRepository selectionRepository = mock(MatchSelectionRepository.class);
        MatchGameRepository gameRepository = mock(MatchGameRepository.class);
        JsonNode fixtures = JSON.readTree(FIXTURES);
        when(apiFootballService.findFixturesByDate(TODAY, SAO_PAULO.getId())).thenReturn(fixtures);

        AtomicReference<MatchSelection> savedSelection = new AtomicReference<>();
        when(selectionRepository.findByDataSelection(TODAY))
                .thenAnswer(invocation -> Optional.ofNullable(savedSelection.get()));
        when(selectionRepository.save(any(MatchSelection.class))).thenAnswer(invocation -> {
            MatchSelection selection = invocation.getArgument(0);
            ReflectionTestUtils.setField(selection, "idSelection", 42);
            savedSelection.set(selection);
            return selection;
        });

        List<MatchGame> savedGames = new ArrayList<>();
        when(gameRepository.findAllByMatchSelection_IdSelectionAndDataMatchGame(42, TODAY))
                .thenAnswer(invocation -> new ArrayList<>(savedGames));
        when(gameRepository.save(any(MatchGame.class))).thenAnswer(invocation -> {
            MatchGame game = invocation.getArgument(0);
            ReflectionTestUtils.setField(game, "idMatchGame", 501);
            savedGames.add(game);
            return game;
        });

        MatchGameRegistrationService service = new MatchGameRegistrationService(
                apiFootballService,
                selectionRepository,
                gameRepository,
                SAO_PAULO.getId(),
                Clock.fixed(Instant.parse("2026-12-28T15:00:00Z"), SAO_PAULO)
        );

        service.registerTodayMatches();
        service.registerTodayMatches();

        verify(selectionRepository, times(1)).save(any(MatchSelection.class));
        verify(gameRepository, times(1)).save(any(MatchGame.class));
        verify(apiFootballService, times(2)).findFixturesByDate(TODAY, SAO_PAULO.getId());
        assertEquals(1, savedGames.size());
        assertEquals("Arsenal", savedGames.getFirst().getEquipeMandante());
        assertEquals("Chelsea", savedGames.getFirst().getEquipeVisitante());
        assertEquals(TODAY, savedGames.getFirst().getDataMatchGame());
        assertEquals(LocalTime.of(20, 30), savedGames.getFirst().getHoraMatchGame());
        assertEquals(42, savedGames.getFirst().getMatchSelection().getIdSelection());
    }

    @Test
    void reusesSelectionAlreadySavedForToday() throws Exception {
        ApiFootballService apiFootballService = mock(ApiFootballService.class);
        MatchSelectionRepository selectionRepository = mock(MatchSelectionRepository.class);
        MatchGameRepository gameRepository = mock(MatchGameRepository.class);
        MatchSelection existingSelection = new MatchSelection();
        existingSelection.setDataSelection(TODAY);
        ReflectionTestUtils.setField(existingSelection, "idSelection", 42);

        when(selectionRepository.findByDataSelection(TODAY)).thenReturn(Optional.of(existingSelection));
        when(apiFootballService.findFixturesByDate(eq(TODAY), eq(SAO_PAULO.getId())))
                .thenReturn(JSON.readTree("[]"));
        when(gameRepository.findAllByMatchSelection_IdSelectionAndDataMatchGame(42, TODAY))
                .thenReturn(List.of());

        MatchGameRegistrationService service = new MatchGameRegistrationService(
                apiFootballService,
                selectionRepository,
                gameRepository,
                SAO_PAULO.getId(),
                Clock.fixed(Instant.parse("2026-12-28T15:00:00Z"), SAO_PAULO)
        );

        service.registerTodayMatches();

        verify(selectionRepository, times(0)).save(any(MatchSelection.class));
        verify(gameRepository, times(0)).save(any(MatchGame.class));
    }
}
