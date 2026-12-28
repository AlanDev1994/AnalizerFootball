package com.alan.Analizer.repository;

import com.alan.Analizer.entity.MatchSelection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface MatchSelectionRepository extends JpaRepository<MatchSelection, Integer> {

    boolean existsByDataSelection(LocalDate dataSelection);

    boolean existsByDataSelectionAndIdSelectionNot(LocalDate dataSelection, Integer idSelection);

    Optional<MatchSelection> findByDataSelection(LocalDate dataSelection);
}
