package com.alan.Analizer.repository;

import com.alan.Analizer.entity.MatchGame;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface MatchGameRepository extends JpaRepository<MatchGame, Integer> {

    List<MatchGame> findAllByMatchSelection_IdSelection(Integer idSelection);

    List<MatchGame> findAllByDataMatchGame(LocalDate dataMatchGame);

    List<MatchGame> findAllByMatchSelection_IdSelectionAndDataMatchGame(
            Integer idSelection,
            LocalDate dataMatchGame
    );
}
