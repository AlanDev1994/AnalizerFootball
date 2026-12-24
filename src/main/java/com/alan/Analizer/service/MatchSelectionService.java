package com.alan.Analizer.service;

import com.alan.Analizer.dto.MatchSelectionRequest;
import com.alan.Analizer.dto.MatchSelectionResponse;
import com.alan.Analizer.entity.MatchSelection;
import com.alan.Analizer.exception.ConflictException;
import com.alan.Analizer.exception.ResourceNotFoundException;
import com.alan.Analizer.repository.MatchSelectionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class MatchSelectionService {

    private static final Logger log = LoggerFactory.getLogger(MatchSelectionService.class);

    private final MatchSelectionRepository repository;

    public MatchSelectionService(MatchSelectionRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<MatchSelectionResponse> findAll() {
        log.info("Consultando todas as seleções");
        List<MatchSelectionResponse> selections = repository.findAll().stream().map(this::toResponse).toList();
        log.info("Consulta de seleções concluída: {} resultado(s)", selections.size());
        return selections;
    }

    @Transactional(readOnly = true)
    public MatchSelectionResponse findById(Integer id) {
        log.info("Consultando seleção id={}", id);
        return toResponse(getEntity(id));
    }

    public MatchSelectionResponse create(MatchSelectionRequest request) {
        if (repository.existsByDataSelection(request.dataSelection())) {
            throw new ConflictException("Já existe uma seleção para a data informada.");
        }
        MatchSelection selection = new MatchSelection();
        selection.setDataSelection(request.dataSelection());
        return toResponse(repository.save(selection));
    }

    public MatchSelectionResponse update(Integer id, MatchSelectionRequest request) {
        MatchSelection selection = getEntity(id);
        if (repository.existsByDataSelectionAndIdSelectionNot(request.dataSelection(), id)) {
            throw new ConflictException("Já existe uma seleção para a data informada.");
        }
        selection.setDataSelection(request.dataSelection());
        return toResponse(repository.save(selection));
    }

    public void delete(Integer id) {
        MatchSelection selection = getEntity(id);
        if (!selection.getMatchGames().isEmpty()) {
            throw new ConflictException("Não é possível excluir uma seleção que possui jogos.");
        }
        repository.delete(selection);
    }

    private MatchSelection getEntity(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Seleção id={} não encontrada", id);
                    return new ResourceNotFoundException("Seleção não encontrada: " + id);
                });
    }

    private MatchSelectionResponse toResponse(MatchSelection selection) {
        return new MatchSelectionResponse(selection.getIdSelection(), selection.getDataSelection());
    }
}
