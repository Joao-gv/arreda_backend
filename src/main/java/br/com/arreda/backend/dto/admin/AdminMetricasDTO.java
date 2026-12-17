package br.com.arreda.backend.dto.admin;

public record AdminMetricasDTO(
        long totalUsuarios,
        long motoristasAprovados,
        long caronasNoMes,
        long caronasConcluidas
) {}
