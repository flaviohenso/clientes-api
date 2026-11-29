package com.example.clientes.dto;

public record ClienteResumoResponse(
        long total,
        long ativos,
        long inativos
) {
}
