package com.example.clientes.dto;

import com.example.clientes.domain.Cliente;

import java.time.Instant;

public record ClienteAnonimizacaoResponse(
        Long id,
        String nome,
        String email,
        boolean ativo,
        Instant criadoEm,
        Instant anonimizadoEm
) {
    public static ClienteAnonimizacaoResponse from(Cliente cliente, Instant anonimizadoEm) {
        return new ClienteAnonimizacaoResponse(
                cliente.getId(),
                cliente.getNome(),
                cliente.getEmail(),
                cliente.isAtivo(),
                cliente.getCriadoEm(),
                anonimizadoEm
        );
    }
}
