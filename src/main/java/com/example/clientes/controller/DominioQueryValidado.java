package com.example.clientes.controller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DominioQueryValidado(
        @NotBlank(message = "O domínio não pode ser vazio ou em branco")
        @Pattern(regexp = "^[a-z0-9.-]+\\.[a-z]{2,}$", message = "Formato de domínio inválido")
        String dominio
) {
}
