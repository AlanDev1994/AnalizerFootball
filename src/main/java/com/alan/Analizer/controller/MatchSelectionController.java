package com.alan.Analizer.controller;

import com.alan.Analizer.dto.MatchSelectionRequest;
import com.alan.Analizer.dto.MatchSelectionResponse;
import com.alan.Analizer.service.MatchSelectionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/match-selections")
public class MatchSelectionController {

    private final MatchSelectionService service;

    public MatchSelectionController(MatchSelectionService service) {
        this.service = service;
    }

    @GetMapping
    public List<MatchSelectionResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public MatchSelectionResponse findById(@PathVariable Integer id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchSelectionResponse create(@Valid @RequestBody MatchSelectionRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public MatchSelectionResponse update(
            @PathVariable Integer id,
            @Valid @RequestBody MatchSelectionRequest request
    ) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        service.delete(id);
    }
}
