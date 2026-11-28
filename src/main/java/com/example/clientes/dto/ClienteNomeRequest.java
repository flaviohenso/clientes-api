package com.example.clientes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO de entrada para atualização parcial exclusiva do nome do cliente.
 */
public record ClienteNomeRequest(
        @NotBlank @Size(min = 2, max = 120) String nome) {

    /**
     * Normaliza espaços nas extremidades antes da avaliação das anotações Bean Validation.
     */
    public ClienteNomeRequest {
        if (nome != null) {
            nome = nome.strip();
        }
    }
}
