package br.com.arreda.backend.enums;

/**
 * Estados da máquina de validação da CNH (S8-07/S8-08).
 * O perfil sem os dois arquivos fica NAO_ENVIADA; o envio completo nasce PENDENTE e a coordenação
 * aprova ou rejeita. Reenvio após rejeição volta para PENDENTE.
 */
public enum StatusCnh {
    NAO_ENVIADA,
    PENDENTE,
    APROVADA,
    REJEITADA
}
