package com.alan.Analizer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "MatchGame")
public class MatchGame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idMatchGame")
    private Integer idMatchGame;

    @Column(name = "equipeMandante", nullable = false, length = 100)
    private String equipeMandante;

    @Column(name = "equipeVisitante", nullable = false, length = 100)
    private String equipeVisitante;

    @Column(name = "dataMatchGame", nullable = false)
    private LocalDate dataMatchGame;

    @Column(name = "horaMatchGame", nullable = false)
    private LocalTime horaMatchGame;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idSelection", nullable = false)
    private MatchSelection matchSelection;

    public MatchGame() {
    }

    public Integer getIdMatchGame() {
        return idMatchGame;
    }

    public String getEquipeMandante() {
        return equipeMandante;
    }

    public void setEquipeMandante(String equipeMandante) {
        this.equipeMandante = equipeMandante;
    }

    public String getEquipeVisitante() {
        return equipeVisitante;
    }

    public void setEquipeVisitante(String equipeVisitante) {
        this.equipeVisitante = equipeVisitante;
    }

    public LocalDate getDataMatchGame() {
        return dataMatchGame;
    }

    public void setDataMatchGame(LocalDate dataMatchGame) {
        this.dataMatchGame = dataMatchGame;
    }

    public LocalTime getHoraMatchGame() {
        return horaMatchGame;
    }

    public void setHoraMatchGame(LocalTime horaMatchGame) {
        this.horaMatchGame = horaMatchGame;
    }

    public MatchSelection getMatchSelection() {
        return matchSelection;
    }

    public void setMatchSelection(MatchSelection matchSelection) {
        this.matchSelection = matchSelection;
    }
}
