package com.example.clientes.repository;

import com.example.clientes.domain.Cliente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ClienteRepositoryPorDominioTest {

    @Autowired
    private ClienteRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();

        Cliente ana = new Cliente("Ana", "ana@empresa.com");
        repository.save(ana);

        Cliente bruno = new Cliente("Bruno", "bruno@EMPRESA.COM");
        bruno.inativar();
        repository.save(bruno);

        Cliente carlos = new Cliente("Carlos", "carlos@outraempresa.com");
        repository.save(carlos);

        Cliente daniela = new Cliente("Daniela", "daniela@sub.empresa.com");
        repository.save(daniela);
    }

    @Test
    @DisplayName("Deve listar clientes pelo sufixo exato '@dominio' ignorando maiúsculas/minúsculas sem casar domínios parciais (AC-1)")
    void deveListarClientesPorDominioIgnorandoCaseSemCasarDominiosParciais() {
        Page<Cliente> resultado = repository.findByEmailEndingWithIgnoreCase("@empresa.com", PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isEqualTo(2);
        assertThat(resultado.getContent())
                .extracting(Cliente::getEmail)
                .containsExactlyInAnyOrder("ana@empresa.com", "bruno@EMPRESA.COM");
    }

    @Test
    @DisplayName("Deve filtrar clientes por sufixo de domínio e ativo=true (AC-2)")
    void deveFiltrarClientesPorDominioEAtivoTrue() {
        Page<Cliente> resultado = repository.findByEmailEndingWithIgnoreCaseAndAtivo(
                "@EMPRESA.COM", true, PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isEqualTo(1);
        assertThat(resultado.getContent().getFirst().getEmail()).isEqualTo("ana@empresa.com");
        assertThat(resultado.getContent().getFirst().isAtivo()).isTrue();
    }

    @Test
    @DisplayName("Deve filtrar clientes por sufixo de domínio e ativo=false (AC-3)")
    void deveFiltrarClientesPorDominioEAtivoFalse() {
        Page<Cliente> resultado = repository.findByEmailEndingWithIgnoreCaseAndAtivo(
                "@empresa.com", false, PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isEqualTo(1);
        assertThat(resultado.getContent().getFirst().getEmail()).isEqualTo("bruno@EMPRESA.COM");
        assertThat(resultado.getContent().getFirst().isAtivo()).isFalse();
    }

    @Test
    @DisplayName("Deve retornar página vazia quando nenhum cliente pertencer ao domínio informado (AC-4)")
    void deveRetornarPaginaVaziaParaDominioInexistente() {
        Page<Cliente> resultado = repository.findByEmailEndingWithIgnoreCase(
                "@inexistente.org", PageRequest.of(0, 10));

        assertThat(resultado.isEmpty()).isTrue();
        assertThat(resultado.getTotalElements()).isZero();
    }
}
