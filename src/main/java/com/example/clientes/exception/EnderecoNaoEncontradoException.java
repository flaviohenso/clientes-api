package com.example.clientes.exception;

public class EnderecoNaoEncontradoException extends RuntimeException {

    public EnderecoNaoEncontradoException(Long enderecoId) {
        super("Endereço %d não encontrado".formatted(enderecoId));
    }

    public EnderecoNaoEncontradoException(String message) {
        super(message);
    }
}
