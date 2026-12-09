package br.com.arreda.backend.dto;

import br.com.arreda.backend.enums.StatusCnh;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Status atual da CNH do motorista autenticado (S8-07). */
public record MotoristaCnhStatusDTO(
        StatusCnh statusCnh,
        String motivoRejeicao,
        LocalDate validadeCnh,
        LocalDateTime avaliadoEm
) {}
