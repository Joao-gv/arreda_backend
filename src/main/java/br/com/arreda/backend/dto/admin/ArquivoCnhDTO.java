package br.com.arreda.backend.dto.admin;

/** Conteúdo do arquivo da CNH para download pela coordenação (S8-08). */
public record ArquivoCnhDTO(
        byte[] conteudo,
        String contentType
) {}
