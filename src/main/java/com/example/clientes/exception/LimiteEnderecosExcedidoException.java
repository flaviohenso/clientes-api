package com.example.clientes.exception;

public class LimiteEnderecosExcedidoException extends RuntimeException {

    public LimiteEnderecosExcedidoException(Long clienteId, int limite) {
        super("Cliente %d atingiu o limite máximo de %d endereços".formatted(clienteId, limite));
    }

    public LimiteEnderecosExcedidoException(String message) {
        super(message);
    }
}
