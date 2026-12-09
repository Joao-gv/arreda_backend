package br.com.arreda.backend.enums;

/**
 * Estados da máquina de validação da CNH (S8-07/S8-08).
 * O motorista envia o documento, que nasce PENDENTE; a coordenação
 * aprova ou rejeita. Reenvio após rejeição volta para PENDENTE.
 */
public enum StatusCnh {
    PENDENTE,
    APROVADA,
    REJEITADA
}
