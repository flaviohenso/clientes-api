package com.example.clientes.service;

import com.example.clientes.domain.Cliente;
import com.example.clientes.dto.ClienteResponse;
import com.example.clientes.dto.ClienteResumoResponse;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.repository.ClienteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServicePorEmailEResumoTest {

    @Mock
    private ClienteRepository repository;

    @InjectMocks
    private ClienteService service;

    @Test
    @DisplayName("Deve buscar cliente ativo por e-mail aplicando trim e preservando dados completos (AC-1)")
    void deveBuscarClienteAtivoPorEmailComTrimECaseInsensitive() {
        Cliente cliente = new Cliente("Maria Silva", "maria@empresa.com");
        ReflectionTestUtils.setField(cliente, "id", 1L);

        when(repository.findByEmailIgnoreCase("MARIA@EMPRESA.COM")).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.buscarPorEmail(" MARIA@EMPRESA.COM ");

        assertThat(resposta.id()).isEqualTo(1L);
        assertThat(resposta.nome()).isEqualTo("Maria Silva");
        assertThat(resposta.email()).isEqualTo("maria@empresa.com");
        assertThat(resposta.ativo()).isTrue();
        assertThat(resposta.criadoEm()).isEqualTo(cliente.getCriadoEm());
        verify(repository).findByEmailIgnoreCase("MARIA@EMPRESA.COM");
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve buscar cliente inativo por e-mail retornando ativo igual a false (AC-2)")
    void deveBuscarClienteInativoPorEmailRetornandoAtivoFalse() {
        Cliente clienteInativo = new Cliente("Cliente Inativo", "inativo@empresa.com");
        ReflectionTestUtils.setField(clienteInativo, "id", 2L);
        clienteInativo.inativar();

        when(repository.findByEmailIgnoreCase("inativo@empresa.com")).thenReturn(Optional.of(clienteInativo));

        ClienteResponse resposta = service.buscarPorEmail("inativo@empresa.com");

        assertThat(resposta.id()).isEqualTo(2L);
        assertThat(resposta.nome()).isEqualTo("Cliente Inativo");
        assertThat(resposta.email()).isEqualTo("inativo@empresa.com");
        assertThat(resposta.ativo()).isFalse();
        verify(repository).findByEmailIgnoreCase("inativo@empresa.com");
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve lançar ClienteNaoEncontradoException com mensagem genérica sem expor PII quando e-mail não existir (AC-3)")
    void deveLancarExcecaoSemPiiQuandoEmailNaoExistir() {
        String emailPesquisado = "naoexiste@empresa.com";
        when(repository.findByEmailIgnoreCase(emailPesquisado)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorEmail("  " + emailPesquisado + "  "))
                .isInstanceOf(ClienteNaoEncontradoException.class)
                .hasMessage("Cliente não encontrado para o e-mail informado")
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain(emailPesquisado));

        verify(repository).findByEmailIgnoreCase(emailPesquisado);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve preservar construtor por ID em ClienteNaoEncontradoException sem quebrar chamadas existentes")
    void devePreservarConstrutorPorIdNaExcecao() {
        ClienteNaoEncontradoException ex = new ClienteNaoEncontradoException(42L);

        assertThat(ex.getMessage()).isEqualTo("Cliente 42 não encontrado");
    }

    @Test
    @DisplayName("Deve obter resumo consolidado com total, ativos e inativos consistentes (AC-6)")
    void deveObterResumoComRegistrosMistos() {
        ClienteResumoResponse resumoEsperado = new ClienteResumoResponse(5L, 3L, 2L);
        when(repository.obterResumo()).thenReturn(resumoEsperado);

        ClienteResumoResponse resultado = service.obterResumo();

        assertThat(resultado.total()).isEqualTo(5L);
        assertThat(resultado.ativos()).isEqualTo(3L);
        assertThat(resultado.inativos()).isEqualTo(2L);
        assertThat(resultado.total()).isEqualTo(resultado.ativos() + resultado.inativos());
        verify(repository).obterResumo();
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve obter resumo com zeros quando base estiver vazia ou retorno nulo (AC-7)")
    void deveObterResumoComZerosQuandoBaseEstiverVazia() {
        when(repository.obterResumo()).thenReturn(new ClienteResumoResponse(0L, 0L, 0L));

        ClienteResumoResponse resultado = service.obterResumo();

        assertThat(resultado).isEqualTo(new ClienteResumoResponse(0L, 0L, 0L));
        verify(repository).obterResumo();
    }

    @Test
    @DisplayName("Deve garantir fallback seguro com zeros caso obterResumo do repositório retorne null")
    void deveRetornarZerosCasoRepositorioRetorneNullNoResumo() {
        when(repository.obterResumo()).thenReturn(null);

        ClienteResumoResponse resultado = service.obterResumo();

        assertThat(resultado).isEqualTo(new ClienteResumoResponse(0L, 0L, 0L));
        verify(repository).obterResumo();
    }

    @Test
    @DisplayName("Deve manter idempotência e segurança em chamadas repetidas de leitura sem alterar estado (AC-8)")
    void deveSerIdempotenteEmChamadasRepetidasDeBuscaPorEmailEResumo() {
        Cliente cliente = new Cliente("Maria Silva", "maria@empresa.com");
        ReflectionTestUtils.setField(cliente, "id", 1L);
        ClienteResumoResponse resumo = new ClienteResumoResponse(5L, 3L, 2L);

        when(repository.findByEmailIgnoreCase("maria@empresa.com")).thenReturn(Optional.of(cliente));
        when(repository.obterResumo()).thenReturn(resumo);

        ClienteResponse primeiraBusca = service.buscarPorEmail("maria@empresa.com");
        ClienteResponse segundaBusca = service.buscarPorEmail("maria@empresa.com");
        ClienteResumoResponse primeiroResumo = service.obterResumo();
        ClienteResumoResponse segundoResumo = service.obterResumo();

        assertThat(primeiraBusca).isEqualTo(segundaBusca);
        assertThat(primeiroResumo).isEqualTo(segundoResumo);
        assertThat(cliente.isAtivo()).isTrue();
        verify(repository, times(2)).findByEmailIgnoreCase("maria@empresa.com");
        verify(repository, times(2)).obterResumo();
        verifyNoMoreInteractions(repository);
    }
}
