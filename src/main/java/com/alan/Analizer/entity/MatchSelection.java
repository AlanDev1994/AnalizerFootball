package com.alan.Analizer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "MatchSelection",
        uniqueConstraints = @UniqueConstraint(name = "uk_match_selection_date", columnNames = "dataSelection")
)
public class MatchSelection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idSelection")
    private Integer idSelection;

    @Column(name = "dataSelection", nullable = false)
    private LocalDate dataSelection;

    @OneToMany(mappedBy = "matchSelection")
    private List<MatchGame> matchGames = new ArrayList<>();

    public MatchSelection() {
    }

    public Integer getIdSelection() {
        return idSelection;
    }

    public LocalDate getDataSelection() {
        return dataSelection;
    }

    public void setDataSelection(LocalDate dataSelection) {
        this.dataSelection = dataSelection;
    }

    public List<MatchGame> getMatchGames() {
        return matchGames;
    }
}
