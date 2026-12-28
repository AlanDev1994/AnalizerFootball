package com.alan.Analizer.service;

import com.alan.Analizer.dto.LiveMatchResponse;
import com.alan.Analizer.entity.MatchGame;
import com.alan.Analizer.exception.ApiFootballException;
import com.alan.Analizer.exception.TelegramBotException;
import com.alan.Analizer.repository.MatchGameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class FootballAlertService {

    private static final Logger log = LoggerFactory.getLogger(FootballAlertService.class);
    private static final Duration SUPERIORITY_DURATION = Duration.ofMinutes(5);
    private static final Duration EXCHANGE_WINDOW = Duration.ofMinutes(5);

    private final ApiFootballService apiFootballService;
    private final TelegramBotService telegramBotService;
    private final MatchGameRepository matchGameRepository;
    private final String botToken;
    private final String alertChatId;
    private final String apiFootballApiKey;
    private final Duration pollingInterval;
    private final Clock clock;
    private final Map<Integer, MatchAlertState> matchStates = new HashMap<>();

    @Autowired
    public FootballAlertService(
            ApiFootballService apiFootballService,
            TelegramBotService telegramBotService,
            MatchGameRepository matchGameRepository,
            @Value("${telegram.bot-token:}") String botToken,
            @Value("${telegram.alert-chat-id:}") String alertChatId,
            @Value("${api-football.api-key:}") String apiFootballApiKey,
            @Value("${football-alerts.polling-delay-ms:60000}") long pollingDelayMs
    ) {
        this(
                apiFootballService,
                telegramBotService,
                matchGameRepository,
                botToken,
                alertChatId,
                apiFootballApiKey,
                pollingDelayMs,
                Clock.systemDefaultZone()
        );
    }

    FootballAlertService(
            ApiFootballService apiFootballService,
            TelegramBotService telegramBotService,
            MatchGameRepository matchGameRepository,
            String botToken,
            String alertChatId,
            String apiFootballApiKey,
            long pollingDelayMs,
            Clock clock
    ) {
        this.apiFootballService = apiFootballService;
        this.telegramBotService = telegramBotService;
        this.matchGameRepository = matchGameRepository;
        this.botToken = botToken;
        this.alertChatId = alertChatId;
        this.apiFootballApiKey = apiFootballApiKey;
        this.pollingInterval = Duration.ofMillis(Math.max(1, pollingDelayMs));
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${football-alerts.polling-delay-ms:60000}")
    public void monitorLiveMatches() {
        if (botToken == null || botToken.isBlank()
                || alertChatId == null || alertChatId.isBlank()
                || apiFootballApiKey == null || apiFootballApiKey.isBlank()) {
            return;
        }

        LocalDate today = LocalDate.now(clock);
        Set<TeamPair> selectedPairs = new HashSet<>();
        for (MatchGame game : matchGameRepository.findAllByDataMatchGame(today)) {
            TeamPair pair = TeamPair.from(game.getEquipeMandante(), game.getEquipeVisitante());
            if (pair != null) {
                selectedPairs.add(pair);
                log.info(
                        "Jogo selecionado para monitoramento: id={} {} x {} em {} às {}",
                        game.getIdMatchGame(),
                        game.getEquipeMandante(),
                        game.getEquipeVisitante(),
                        game.getDataMatchGame(),
                        game.getHoraMatchGame()
                );
            } else {
                log.warn(
                        "Jogo selecionado id={} ignorado no monitoramento: nomes das equipes ausentes ou inválidos.",
                        game.getIdMatchGame()
                );
            }
        }

        Instant now = clock.instant();
        if (selectedPairs.isEmpty()) {
            log.info("Nenhum jogo válido selecionado para monitoramento em {}.", today);
            processMatchesThatStopped(Set.of(), selectedPairs, now);
            return;
        }

        JsonNode liveMatches;
        try {
            liveMatches = apiFootballService.findLiveMatches();
        } catch (ApiFootballException exception) {
            log.warn("Não foi possível consultar partidas ao vivo para os alertas: {}", exception.getMessage());
            return;
        }

        Set<Integer> liveFixtureIds = new HashSet<>();
        for (JsonNode match : liveMatches) {
            int fixtureId = match.path("fixture").path("id").asInt(-1);
            if (fixtureId < 1) {
                log.warn("Partida ao vivo sem ID de fixture; ignorando no monitor de alertas.");
                continue;
            }
            TeamPair pair = TeamPair.from(
                    match.path("teams").path("home").path("name").asText(null),
                    match.path("teams").path("away").path("name").asText(null)
            );
            if (pair == null || !selectedPairs.contains(pair)) {
                continue;
            }
            liveFixtureIds.add(fixtureId);
            log.info(
                    "Monitorando jogo ao vivo: fixtureId={} {} x {}",
                    fixtureId,
                    match.path("teams").path("home").path("name").asText(),
                    match.path("teams").path("away").path("name").asText()
            );

            try {
                LiveMatchResponse statistics = apiFootballService.findLiveMatch(fixtureId);
                MatchAlertState state = matchStates.computeIfAbsent(fixtureId, ignored -> new MatchAlertState());
                state.selectedPair = pair;
                analyseMatch(fixtureId, match, statistics, state, now);
            } catch (ApiFootballException exception) {
                log.warn("Não foi possível consultar estatísticas da partida {}: {}", fixtureId, exception.getMessage());
            }
        }

        processMatchesThatStopped(liveFixtureIds, selectedPairs, now);
    }

    private void analyseMatch(
            int fixtureId,
            JsonNode match,
            LiveMatchResponse statistics,
            MatchAlertState state,
            Instant now
    ) {
        MatchSnapshot snapshot = MatchSnapshot.from(statistics);
        if (snapshot == null) {
            log.debug("Estatísticas incompletas para a partida {}; aguardando próxima consulta.", fixtureId);
            return;
        }

        if (state.lastObservedAt != null
                && Duration.between(state.lastObservedAt, now).compareTo(pollingInterval.multipliedBy(2)) > 0) {
            state.superioritySince = null;
            state.dominantTeam = null;
            state.superiorityAlerted = false;
            state.hyperAlerted = false;
        }
        state.lastObservedAt = now;

        MatchDetails details = MatchDetails.from(match, statistics);
        addSample(state, snapshot, now);

        Dominance dominance = findDominance(snapshot);
        if (dominance == null) {
            state.superioritySince = null;
            state.dominantTeam = null;
            state.superiorityAlerted = false;
            state.hyperAlerted = false;
        } else {
            if (!Objects.equals(state.dominantTeam, dominance.team())) {
                state.dominantTeam = dominance.team();
                state.superioritySince = now;
                state.superiorityAlerted = false;
                state.hyperAlerted = false;
            }

            if (!state.superiorityAlerted
                    && Duration.between(state.superioritySince, now).compareTo(SUPERIORITY_DURATION) >= 0) {
                String message = dominance.hyper()
                        ? hyperDominanceMessage(details, snapshot, dominance.team())
                        : dominanceMessage(details, snapshot, dominance.team());
                if (!sendAlert(message)) {
                    return;
                }
                state.superiorityAlerted = true;
                state.hyperAlerted = dominance.hyper();
                state.followUps.addLast(new FollowUp(
                        now.plus(SUPERIORITY_DURATION),
                        dominance.team(),
                        details
                ));
            } else if (state.superiorityAlerted && dominance.hyper() && !state.hyperAlerted) {
                if (sendAlert(hyperDominanceMessage(details, snapshot, dominance.team()))) {
                    state.hyperAlerted = true;
                }
            }
        }

        if (!state.exchangeAlerted && hasFrequentShotsFromBothTeams(state, snapshot, now)) {
            state.exchangeAlerted = sendAlert(exchangeMessage(details, snapshot));
        }

        sendDueFollowUps(state, snapshot, details, now, true);
    }

    private Dominance findDominance(MatchSnapshot snapshot) {
        double possessionDifference = snapshot.homePossession() - snapshot.awayPossession();
        int shotsDifference = snapshot.homeShots() - snapshot.awayShots();
        int targetShotsDifference = snapshot.homeShotsOnTarget() - snapshot.awayShotsOnTarget();

        if (Math.abs(possessionDifference) < 10 || Math.abs(shotsDifference) < 2) {
            return null;
        }

        boolean homeDominates = possessionDifference > 0 && shotsDifference > 0;
        boolean awayDominates = possessionDifference < 0 && shotsDifference < 0;
        if (!homeDominates && !awayDominates) {
            return null;
        }

        boolean hyper = Math.abs(possessionDifference) >= 20
                && Math.abs(shotsDifference) >= 5
                && Math.abs(targetShotsDifference) >= 3
                && (homeDominates == (targetShotsDifference > 0));
        return new Dominance(homeDominates, hyper);
    }

    private void addSample(MatchAlertState state, MatchSnapshot snapshot, Instant now) {
        state.samples.addLast(new TimedSnapshot(now, snapshot));
        Instant oldestUsefulSample = now.minus(EXCHANGE_WINDOW).minus(pollingInterval);
        while (state.samples.size() > 1
                && state.samples.getFirst().observedAt().isBefore(oldestUsefulSample)) {
            state.samples.removeFirst();
        }
    }

    private boolean hasFrequentShotsFromBothTeams(MatchAlertState state, MatchSnapshot current, Instant now) {
        Instant windowStart = now.minus(EXCHANGE_WINDOW);
        TimedSnapshot start = null;
        for (TimedSnapshot sample : state.samples) {
            if (!sample.observedAt().isAfter(windowStart)) {
                start = sample;
            } else {
                break;
            }
        }
        if (start == null) {
            return false;
        }

        return current.homeShots() - start.snapshot().homeShots() >= 2
                && current.awayShots() - start.snapshot().awayShots() >= 2;
    }

    private void sendDueFollowUps(
            MatchAlertState state,
            MatchSnapshot snapshot,
            MatchDetails currentDetails,
            Instant now,
            boolean matchIsLive
    ) {
        Iterator<FollowUp> followUps = state.followUps.iterator();
        while (followUps.hasNext()) {
            FollowUp followUp = followUps.next();
            if (followUp.dueAt().isAfter(now)) {
                break;
            }

            boolean stillDominant = matchIsLive
                    && findDominance(snapshot) != null
                    && findDominance(snapshot).team() == followUp.homeTeam();
            String message = stillDominant
                    ? "🔎 Acompanhamento da superioridade\n"
                            + currentDetails.fixtureDescription()
                            + "\nA superioridade continua após mais de 5 minutos."
                    : "🔎 Acompanhamento da superioridade\n"
                            + currentDetails.fixtureDescription()
                            + "\nA superioridade não se manteve após mais 5 minutos.";
            if (sendAlert(message)) {
                followUps.remove();
            } else {
                break;
            }
        }
    }

    private void processMatchesThatStopped(
            Set<Integer> liveFixtureIds,
            Set<TeamPair> selectedPairs,
            Instant now
    ) {
        Iterator<Map.Entry<Integer, MatchAlertState>> states = matchStates.entrySet().iterator();
        while (states.hasNext()) {
            Map.Entry<Integer, MatchAlertState> entry = states.next();
            MatchAlertState state = entry.getValue();
            if (!selectedPairs.contains(state.selectedPair)) {
                states.remove();
                continue;
            }
            if (liveFixtureIds.contains(entry.getKey())) {
                continue;
            }

            while (!state.followUps.isEmpty() && !state.followUps.getFirst().dueAt().isAfter(now)) {
                FollowUp followUp = state.followUps.getFirst();
                boolean sent = sendAlert(
                        "🔎 Acompanhamento da superioridade\n"
                                + followUp.details().fixtureDescription()
                                + "\nA partida saiu da lista de jogos ao vivo; não foi possível confirmar se a superioridade se manteve."
                );
                if (!sent) {
                    break;
                }
                state.followUps.removeFirst();
            }
            if (state.followUps.isEmpty()) {
                states.remove();
            }
        }
    }

    private String dominanceMessage(MatchDetails details, MatchSnapshot snapshot, boolean homeDominant) {
        return "⚠️ SUPERIORIDADE POR 5 MINUTOS\n"
                + details.fixtureDescription()
                + "\nEquipe superior: " + details.teamName(homeDominant)
                + "\nPosse: " + format(snapshot.homePossession()) + "% x "
                + format(snapshot.awayPossession()) + "%"
                + "\nFinalizações: " + snapshot.homeShots() + " x " + snapshot.awayShots()
                + "\nNo alvo: " + snapshot.homeShotsOnTarget() + " x " + snapshot.awayShotsOnTarget();
    }

    private String hyperDominanceMessage(MatchDetails details, MatchSnapshot snapshot, boolean homeDominant) {
        return "🚨🚨 SUPERIORIDADE EXTREMA 🚨🚨\n"
                + details.fixtureDescription()
                + "\nEquipe amplamente superior: " + details.teamName(homeDominant)
                + "\nPosse: " + format(snapshot.homePossession()) + "% x "
                + format(snapshot.awayPossession()) + "%"
                + "\nFinalizações: " + snapshot.homeShots() + " x " + snapshot.awayShots()
                + "\nNo alvo: " + snapshot.homeShotsOnTarget() + " x " + snapshot.awayShotsOnTarget()
                + "\nA vantagem supera os critérios de superioridade extrema.";
    }

    private String exchangeMessage(MatchDetails details, MatchSnapshot snapshot) {
        return "🔄 TROCAÇÃO DE FINALIZAÇÕES\n"
                + details.fixtureDescription()
                + "\nAs duas equipes fizeram ao menos 2 finalizações nos últimos 5 minutos."
                + "\nFinalizações: " + snapshot.homeShots() + " x " + snapshot.awayShots()
                + "\nNo alvo: " + snapshot.homeShotsOnTarget() + " x " + snapshot.awayShotsOnTarget();
    }

    private boolean sendAlert(String message) {
        try {
            telegramBotService.sendMessage(alertChatId, message);
            return true;
        } catch (TelegramBotException exception) {
            log.warn("Falha ao enviar alerta de partida pelo Telegram: {}", exception.getMessage());
            return false;
        }
    }

    private String format(double value) {
        return value == (long) value ? Long.toString((long) value) : Double.toString(value);
    }

    private record TeamPair(String home, String away) {
        private static TeamPair from(String home, String away) {
            String normalizedHome = normalizeTeamName(home);
            String normalizedAway = normalizeTeamName(away);
            return normalizedHome.isEmpty() || normalizedAway.isEmpty()
                    ? null
                    : new TeamPair(normalizedHome, normalizedAway);
        }

        private static String normalizeTeamName(String name) {
            if (name == null) {
                return "";
            }
            return Normalizer.normalize(name, Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "")
                    .replaceAll("[^\\p{Alnum}]", "")
                    .toLowerCase(Locale.ROOT);
        }
    }

    private record Dominance(boolean team, boolean hyper) {
    }

    private record TimedSnapshot(Instant observedAt, MatchSnapshot snapshot) {
    }

    private record FollowUp(Instant dueAt, boolean homeTeam, MatchDetails details) {
    }

    private record MatchDetails(
            String homeName,
            String awayName,
            String competition,
            Integer minute,
            Integer homeGoals,
            Integer awayGoals
    ) {
        private static MatchDetails from(JsonNode match, LiveMatchResponse statistics) {
            return new MatchDetails(
                    statistics.equipeMandante(),
                    statistics.equipeVisitante(),
                    statistics.competicao(),
                    statistics.minutoJogo(),
                    nullableInt(match.path("goals").path("home")),
                    nullableInt(match.path("goals").path("away"))
            );
        }

        private String teamName(boolean homeTeam) {
            return homeTeam ? homeName : awayName;
        }

        private String fixtureDescription() {
            StringBuilder description = new StringBuilder()
                    .append(homeName)
                    .append(" ")
                    .append(homeGoals == null ? "-" : homeGoals)
                    .append(" x ")
                    .append(awayGoals == null ? "-" : awayGoals)
                    .append(" ")
                    .append(awayName);
            if (competition != null && !competition.isBlank()) {
                description.append("\nCompetição: ").append(competition);
            }
            if (minute != null) {
                description.append("\nMinuto: ").append(minute).append("'");
            }
            return description.toString();
        }

        private static Integer nullableInt(JsonNode node) {
            return node.isMissingNode() || node.isNull() ? null : node.asInt();
        }
    }

    private record MatchSnapshot(
            int homeShots,
            int homeShotsOnTarget,
            double homePossession,
            int awayShots,
            int awayShotsOnTarget,
            double awayPossession
    ) {
        private static MatchSnapshot from(LiveMatchResponse match) {
            Integer homeShots = parseInteger(match.totalFinalizacoesMandante());
            Integer homeShotsOnTarget = parseInteger(match.finalizacoesNoAlvoMandante());
            Double homePossession = parseDouble(match.posseBolaMandante());
            Integer awayShots = parseInteger(match.totalFinalizacoesVisitante());
            Integer awayShotsOnTarget = parseInteger(match.finalizacoesNoAlvoVisitante());
            Double awayPossession = parseDouble(match.posseBolaVisitante());
            if (homeShots == null || homeShotsOnTarget == null || homePossession == null
                    || awayShots == null || awayShotsOnTarget == null || awayPossession == null) {
                return null;
            }
            return new MatchSnapshot(
                    homeShots,
                    homeShotsOnTarget,
                    homePossession,
                    awayShots,
                    awayShotsOnTarget,
                    awayPossession
            );
        }

        private static Integer parseInteger(String value) {
            try {
                return value == null ? null : Integer.valueOf(value.trim());
            } catch (NumberFormatException exception) {
                return null;
            }
        }

        private static Double parseDouble(String value) {
            try {
                return value == null ? null : Double.valueOf(value.replace("%", "").trim());
            } catch (NumberFormatException exception) {
                return null;
            }
        }
    }

    private static final class MatchAlertState {
        private final ArrayDeque<TimedSnapshot> samples = new ArrayDeque<>();
        private final ArrayDeque<FollowUp> followUps = new ArrayDeque<>();
        private TeamPair selectedPair;
        private Instant lastObservedAt;
        private Instant superioritySince;
        private Boolean dominantTeam;
        private boolean superiorityAlerted;
        private boolean hyperAlerted;
        private boolean exchangeAlerted;
    }
}
