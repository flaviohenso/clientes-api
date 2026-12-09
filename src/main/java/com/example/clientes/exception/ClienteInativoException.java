package com.example.clientes.exception;

public class ClienteInativoException extends RuntimeException {

    public ClienteInativoException(Long clienteId) {
        super("Cliente %d está inativo e não permite esta operação".formatted(clienteId));
    }

    public ClienteInativoException(String message) {
        super(message);
    }
}
