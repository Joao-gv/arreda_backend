package br.com.arreda.backend.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record PaginaDTO<T>(
        List<T> content,
        int pagina,
        int tamanho,
        long totalElements,
        int totalPages
) {
    public static <T> PaginaDTO<T> de(Page<T> page){
        return new PaginaDTO<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
