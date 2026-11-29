package com.example.clientes.exception;

public class ClienteNaoEncontradoException extends RuntimeException {

    public ClienteNaoEncontradoException(Long id) {
        super("Cliente %d não encontrado".formatted(id));
    }

    public ClienteNaoEncontradoException(String mensagem) {
        super(mensagem);
    }

    public static ClienteNaoEncontradoException paraEmailInformado() {
        return new ClienteNaoEncontradoException("Cliente não encontrado para o e-mail informado");
    }
}
