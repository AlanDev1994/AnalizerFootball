package com.alan.Analizer.dto;

public record LiveMatchResponse(
        String equipeMandante,
        String equipeVisitante,
        String competicao,
        Integer minutoJogo,
        String totalFinalizacoesMandante,
        String finalizacoesNoAlvoMandante,
        String finalizacoesDentroAreaMandante,
        String escanteiosMandante,
        String posseBolaMandante,
        String passesCertosMandante,
        String totalFinalizacoesVisitante,
        String finalizacoesNoAlvoVisitante,
        String finalizacoesDentroAreaVisitante,
        String escanteiosVisitante,
        String posseBolaVisitante,
        String passesCertosVisitante
) {
}
