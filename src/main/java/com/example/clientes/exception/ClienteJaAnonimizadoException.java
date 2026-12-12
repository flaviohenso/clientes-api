package com.example.clientes.exception;

public class ClienteJaAnonimizadoException extends RuntimeException {
    public ClienteJaAnonimizadoException(Long id) {
        super("Cliente %d já está anonimizado".formatted(id));
    }
}
