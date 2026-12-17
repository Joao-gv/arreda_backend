package br.com.arreda.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MotivoCancelamentoDTO(
        @NotBlank(message = "O motivo do cancelamento é obrigatório.")
        @Size(max = 1000, message = "O motivo deve ter no máximo 1000 caracteres.")
        String motivo
) {
}
