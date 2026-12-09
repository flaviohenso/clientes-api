package com.example.clientes.dto;

public record EnderecoResponse(
        Long id,
        Long clienteId,
        String cep,
        String logradouro,
        String numero,
        String complemento,
        String bairro,
        String cidade,
        String uf,
        boolean principal
) {
}
