package com.alan.Analizer.service;

import com.alan.Analizer.dto.MatchGameRequest;
import com.alan.Analizer.dto.MatchGameResponse;
import com.alan.Analizer.entity.MatchGame;
import com.alan.Analizer.entity.MatchSelection;
import com.alan.Analizer.exception.ResourceNotFoundException;
import com.alan.Analizer.repository.MatchGameRepository;
import com.alan.Analizer.repository.MatchSelectionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class MatchGameService {

    private static final Logger log = LoggerFactory.getLogger(MatchGameService.class);

    private final MatchGameRepository gameRepository;
    private final MatchSelectionRepository selectionRepository;

    public MatchGameService(
            MatchGameRepository gameRepository,
            MatchSelectionRepository selectionRepository
    ) {
        this.gameRepository = gameRepository;
        this.selectionRepository = selectionRepository;
    }

    @Transactional(readOnly = true)
    public List<MatchGameResponse> findAll() {
        log.info("Consultando todos os jogos");
        List<MatchGameResponse> games = gameRepository.findAll().stream().map(this::toResponse).toList();
        log.info("Consulta de jogos concluída: {} resultado(s)", games.size());
        return games;
    }

    @Transactional(readOnly = true)
    public List<MatchGameResponse> findAllBySelection(Integer idSelection) {
        log.info("Consultando jogos da seleção id={}", idSelection);
        requireSelection(idSelection);
        List<MatchGameResponse> games = gameRepository.findAllByMatchSelection_IdSelection(idSelection)
                .stream().map(this::toResponse).toList();
        log.info("Consulta de jogos da seleção id={} concluída: {} resultado(s)", idSelection, games.size());
        return games;
    }

    @Transactional(readOnly = true)
    public MatchGameResponse findById(Integer id) {
        log.info("Consultando jogo id={}", id);
        return toResponse(getGame(id));
    }

    public MatchGameResponse create(MatchGameRequest request) {
        MatchGame game = new MatchGame();
        updateFields(game, request);
        return toResponse(gameRepository.save(game));
    }

    public MatchGameResponse update(Integer id, MatchGameRequest request) {
        MatchGame game = getGame(id);
        updateFields(game, request);
        return toResponse(gameRepository.save(game));
    }

    public void delete(Integer id) {
        gameRepository.delete(getGame(id));
    }

    private void updateFields(MatchGame game, MatchGameRequest request) {
        game.setEquipeMandante(request.equipeMandante().trim());
        game.setEquipeVisitante(request.equipeVisitante().trim());
        game.setDataMatchGame(request.dataMatchGame());
        game.setHoraMatchGame(request.horaMatchGame());
        game.setMatchSelection(requireSelection(request.idSelection()));
    }

    private MatchSelection requireSelection(Integer id) {
        return selectionRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Seleção id={} não encontrada durante consulta de jogos", id);
                    return new ResourceNotFoundException("Seleção não encontrada: " + id);
                });
    }

    private MatchGame getGame(Integer id) {
        return gameRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Jogo id={} não encontrado", id);
                    return new ResourceNotFoundException("Jogo não encontrado: " + id);
                });
    }

    private MatchGameResponse toResponse(MatchGame game) {
        return new MatchGameResponse(
                game.getIdMatchGame(),
                game.getEquipeMandante(),
                game.getEquipeVisitante(),
                game.getDataMatchGame(),
                game.getHoraMatchGame(),
                game.getMatchSelection().getIdSelection()
        );
    }
}
