package com.alan.Analizer.controller;

import com.alan.Analizer.dto.MatchGameRequest;
import com.alan.Analizer.dto.MatchGameResponse;
import com.alan.Analizer.service.MatchGameService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/match-games")
public class MatchGameController {

    private final MatchGameService service;

    public MatchGameController(MatchGameService service) {
        this.service = service;
    }

    @GetMapping
    public List<MatchGameResponse> findAll(@RequestParam(required = false) Integer idSelection) {
        return idSelection == null ? service.findAll() : service.findAllBySelection(idSelection);
    }

    @GetMapping("/{id}")
    public MatchGameResponse findById(@PathVariable Integer id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchGameResponse create(@Valid @RequestBody MatchGameRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public MatchGameResponse update(
            @PathVariable Integer id,
            @Valid @RequestBody MatchGameRequest request
    ) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        service.delete(id);
    }
}
