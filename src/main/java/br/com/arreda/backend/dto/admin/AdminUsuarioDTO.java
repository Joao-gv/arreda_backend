package br.com.arreda.backend.dto.admin;

import java.time.LocalDateTime;

public record AdminUsuarioDTO(
        Long id,
        String nome,
        String email,
        String telefone,
        String papel,
        boolean emailVerificado,
        boolean ehMotorista,
        LocalDateTime criadoEm
) {}
