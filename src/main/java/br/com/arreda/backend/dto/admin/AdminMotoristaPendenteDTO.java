package br.com.arreda.backend.dto.admin;

import br.com.arreda.backend.enums.StatusCnh;

import java.time.LocalDate;

public record AdminMotoristaPendenteDTO(
        Long perfilId,
        Long usuarioId,
        String nome,
        String email,
        String cnh,
        LocalDate validadeCnh,
        StatusCnh statusCnh
) {}
