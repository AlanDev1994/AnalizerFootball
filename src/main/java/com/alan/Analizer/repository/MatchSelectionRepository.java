package com.alan.Analizer.repository;

import com.alan.Analizer.entity.MatchSelection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchSelectionRepository extends JpaRepository<MatchSelection, Integer> {

    boolean existsByDataSelection(java.time.LocalDate dataSelection);

    boolean existsByDataSelectionAndIdSelectionNot(java.time.LocalDate dataSelection, Integer idSelection);
}
