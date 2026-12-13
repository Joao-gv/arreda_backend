package br.com.arreda.backend.dto.admin;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Dados conferidos pela coordenação ao aprovar uma CNH (S8-08). */
public record AprovarCnhDTO(
        @NotNull(message = "Informe a data de validade conferida da CNH.")
        @FutureOrPresent(message = "Não é possível aprovar uma CNH com validade vencida.")
        LocalDate validadeCnh
) {}
