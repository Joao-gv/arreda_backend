package br.com.arreda.backend.dto.admin;

import jakarta.validation.constraints.NotBlank;

/** Motivo obrigatório para rejeitar uma CNH (S8-08). */
public record RejeitarCnhDTO(
        @NotBlank(message = "Informe o motivo da rejeição.")
        String motivo
) {}
