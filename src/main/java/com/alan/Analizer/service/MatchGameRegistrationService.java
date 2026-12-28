package com.alan.Analizer.service;

import com.alan.Analizer.entity.MatchGame;
import com.alan.Analizer.entity.MatchSelection;
import com.alan.Analizer.exception.ApiFootballException;
import com.alan.Analizer.repository.MatchGameRepository;
import com.alan.Analizer.repository.MatchSelectionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class MatchGameRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(MatchGameRegistrationService.class);
    private static final Map<Integer, String> SUPPORTED_LEAGUES = Map.of(
            78, "Bundesliga",
            79, "2. Bundesliga",
            94, "Primeira Liga",
            140, "La Liga",
            141, "La Liga 2",
            135, "Serie A (Itália)",
            39, "Premier League",
            61, "Ligue 1",
            71, "Brasileirão Série A",
            72, "Brasileirão Série B"
    );

    private final ApiFootballService apiFootballService;
    private final MatchSelectionRepository selectionRepository;
    private final MatchGameRepository gameRepository;
    private final String timezone;
    private final Clock clock;

    @Autowired
    public MatchGameRegistrationService(
            ApiFootballService apiFootballService,
            MatchSelectionRepository selectionRepository,
            MatchGameRepository gameRepository,
            @Value("${match-game.timezone:America/Sao_Paulo}") String timezone
    ) {
        this(apiFootballService, selectionRepository, gameRepository, timezone, Clock.system(ZoneId.of(timezone)));
    }

    MatchGameRegistrationService(
            ApiFootballService apiFootballService,
            MatchSelectionRepository selectionRepository,
            MatchGameRepository gameRepository,
            String timezone,
            Clock clock
    ) {
        this.apiFootballService = apiFootballService;
        this.selectionRepository = selectionRepository;
        this.gameRepository = gameRepository;
        this.timezone = timezone;
        this.clock = clock;
    }

    @Scheduled(
            cron = "${match-game.registration-cron:0 0 0 * * *}",
            zone = "${match-game.timezone:America/Sao_Paulo}"
    )
    @Transactional
    public void registerTodayMatches() {
        LocalDate today = LocalDate.now(clock);
        log.info("Iniciando cadastro automático dos jogos de {}", today);

        Optional<MatchSelection> existingSelection = selectionRepository.findByDataSelection(today);
        MatchSelection selection;
        if (existingSelection.isPresent()) {
            selection = existingSelection.get();
            log.info(
                    "MatchSelection existente reutilizado: id={} data={}",
                    selection.getIdSelection(),
                    today
            );
        } else {
            MatchSelection newSelection = new MatchSelection();
            newSelection.setDataSelection(today);
            selection = selectionRepository.save(newSelection);
            log.info(
                    "MatchSelection cadastrado: id={} data={}",
                    selection.getIdSelection(),
                    today
            );
        }

        List<MatchGame> existingGames = gameRepository
                .findAllByMatchSelection_IdSelectionAndDataMatchGame(selection.getIdSelection(), today);
        JsonNode fixtures = apiFootballService.findFixturesByDate(today, timezone);
        int createdCount = 0;
        int ignoredCount = 0;

        for (JsonNode fixture : fixtures) {
            JsonNode league = fixture.path("league");
            int leagueId = league.path("id").asInt(-1);
            String competitionName = SUPPORTED_LEAGUES.get(leagueId);
            if (competitionName == null) {
                ignoredCount++;
                continue;
            }

            String homeTeam = textOrNull(fixture.path("teams").path("home").path("name"));
            String awayTeam = textOrNull(fixture.path("teams").path("away").path("name"));
            String fixtureDate = textOrNull(fixture.path("fixture").path("date"));
            if (homeTeam == null || awayTeam == null || fixtureDate == null) {
                log.warn(
                        "Partida da competição {} ignorada: faltam equipes ou data (fixtureId={})",
                        competitionName,
                        fixture.path("fixture").path("id").asInt(-1)
                );
                ignoredCount++;
                continue;
            }

            var kickoff = OffsetDateTime.parse(fixtureDate);
            if (existingGames.stream().anyMatch(game ->
                    game.getHoraMatchGame().equals(kickoff.toLocalTime())
                            && game.getEquipeMandante().equalsIgnoreCase(homeTeam)
                            && game.getEquipeVisitante().equalsIgnoreCase(awayTeam))) {
                log.info(
                        "Partida já cadastrada, ignorada: {} x {} | {} | {} às {}",
                        homeTeam,
                        awayTeam,
                        competitionName,
                        today,
                        kickoff.toLocalTime()
                );
                ignoredCount++;
                continue;
            }

            MatchGame game = new MatchGame();
            game.setEquipeMandante(homeTeam);
            game.setEquipeVisitante(awayTeam);
            game.setDataMatchGame(today);
            game.setHoraMatchGame(kickoff.toLocalTime());
            game.setMatchSelection(selection);
            MatchGame savedGame = gameRepository.save(game);
            existingGames.add(savedGame);
            createdCount++;
            log.info(
                    "MatchGame cadastrado: id={} {} x {} | {} | {} às {}",
                    savedGame.getIdMatchGame(),
                    homeTeam,
                    awayTeam,
                    competitionName,
                    today,
                    kickoff.toLocalTime()
            );
        }

        log.info(
                "Cadastro automático de {} concluído: {} jogo(s) cadastrado(s), {} ignorado(s)",
                today,
                createdCount,
                ignoredCount
        );
    }

    private String textOrNull(JsonNode node) {
        return node.isMissingNode() || node.isNull() || node.asText().isBlank() ? null : node.asText();
    }
}
