package com.example.clientes.dto;

import jakarta.validation.constraints.NotNull;

public record ClienteStatusRequest(
        @NotNull(message = "O campo ativo é obrigatório") Boolean ativo
) {
}
