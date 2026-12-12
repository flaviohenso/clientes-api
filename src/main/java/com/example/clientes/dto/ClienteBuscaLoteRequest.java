package com.example.clientes.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ClienteBuscaLoteRequest(
        @NotEmpty(message = "A lista de IDs deve conter ao menos um identificador")
        @Size(max = 100, message = "A lista de IDs deve conter no máximo 100 identificadores")
        List<@NotNull(message = "Cada ID deve ser informado") @Positive(message = "Cada ID deve ser um inteiro positivo") Long> ids,
        Boolean apenasAtivos
) {
}
