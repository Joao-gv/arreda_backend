package br.com.arreda.backend.dto.admin;

import java.time.LocalDate;

public record AdminMotoristaPendenteDTO(
        Long perfilId,
        Long usuarioId,
        String nome,
        String email,
        String cnh,
        LocalDate validadeCnh,
        String statusValidacao
) {}
