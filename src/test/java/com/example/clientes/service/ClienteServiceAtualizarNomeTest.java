package com.example.clientes.service;

import com.example.clientes.domain.Cliente;
import com.example.clientes.dto.ClienteNomeRequest;
import com.example.clientes.dto.ClienteResponse;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.repository.ClienteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceAtualizarNomeTest {

    @Mock
    ClienteRepository repository;

    @InjectMocks
    ClienteService service;

    @Test
    @DisplayName("Deve atualizar o nome de cliente ativo preservando email, ativo e criadoEm (AC-1)")
    void deveAtualizarNomeDeClienteAtivoPreservandoDemaisCampos() {
        Instant criadoEmOriginal = Instant.parse("2026-01-10T10:00:00Z");
        Cliente cliente = criarCliente(1L, "Ana Souza", "ana.souza@exemplo.com", criadoEmOriginal, true);

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(1L, new ClienteNomeRequest("Maria Silva"));

        assertThat(resposta.id()).isEqualTo(1L);
        assertThat(resposta.nome()).isEqualTo("Maria Silva");
        assertThat(resposta.email()).isEqualTo("ana.souza@exemplo.com");
        assertThat(resposta.ativo()).isTrue();
        assertThat(resposta.criadoEm()).isEqualTo(criadoEmOriginal);
        assertThat(cliente.getNome()).isEqualTo("Maria Silva");
        assertThat(cliente.getEmail()).isEqualTo("ana.souza@exemplo.com");
        assertThat(cliente.isAtivo()).isTrue();
        assertThat(cliente.getCriadoEm()).isEqualTo(criadoEmOriginal);
        verify(cliente).atualizarNome("Maria Silva");
        verify(cliente, never()).atualizar(any(), any());
        verify(cliente, never()).atualizarEmail(any());
        verify(cliente, never()).inativar();
        verify(cliente, never()).reativar();
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve remover espaços das extremidades do nome mantendo demais campos inalterados (AC-2)")
    void deveRemoverEspacosDasExtremidadesAoAtualizarNome() {
        Instant criadoEmOriginal = Instant.parse("2026-01-10T10:00:00Z");
        Cliente cliente = criarCliente(1L, "Ana Souza", "ana.souza@exemplo.com", criadoEmOriginal, false);

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(1L, new ClienteNomeRequest("  Maria Silva  "));

        assertThat(resposta.nome()).isEqualTo("Maria Silva");
        assertThat(resposta.email()).isEqualTo("ana.souza@exemplo.com");
        assertThat(resposta.ativo()).isTrue();
        assertThat(resposta.criadoEm()).isEqualTo(criadoEmOriginal);
        assertThat(cliente.getNome()).isEqualTo("Maria Silva");
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve preservar espaços internos ao remover espaços das extremidades do nome (AC-2)")
    void devePreservarEspacosInternosAoNormalizarExtremidadesDoNome() {
        Instant criadoEmOriginal = Instant.parse("2026-01-10T10:00:00Z");
        Cliente cliente = criarCliente(1L, "Ana Souza", "ana.souza@exemplo.com", criadoEmOriginal, false);

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(1L, new ClienteNomeRequest("  Maria   da  Silva  "));

        assertThat(resposta.nome()).isEqualTo("Maria   da  Silva");
        assertThat(resposta.email()).isEqualTo("ana.souza@exemplo.com");
        assertThat(resposta.ativo()).isTrue();
        assertThat(resposta.criadoEm()).isEqualTo(criadoEmOriginal);
        assertThat(cliente.getNome()).isEqualTo("Maria   da  Silva");
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve atualizar o nome de cliente inativo mantendo ativo=false, email e criadoEm (AC-3)")
    void deveAtualizarNomeDeClienteInativoMantendoAtivoFalseEDemaisCampos() {
        Instant criadoEmOriginal = Instant.parse("2026-01-05T08:30:00Z");
        Cliente cliente = criarClienteInativo(2L, "Carlos Lima", "carlos@exemplo.com", criadoEmOriginal, true);
        assertThat(cliente.isAtivo()).isFalse();

        when(repository.findById(2L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(2L, new ClienteNomeRequest("Carlos Alberto Lima"));

        assertThat(resposta.id()).isEqualTo(2L);
        assertThat(resposta.nome()).isEqualTo("Carlos Alberto Lima");
        assertThat(resposta.ativo()).isFalse();
        assertThat(resposta.email()).isEqualTo("carlos@exemplo.com");
        assertThat(resposta.criadoEm()).isEqualTo(criadoEmOriginal);
        assertThat(cliente.getNome()).isEqualTo("Carlos Alberto Lima");
        assertThat(cliente.isAtivo()).isFalse();
        assertThat(cliente.getEmail()).isEqualTo("carlos@exemplo.com");
        assertThat(cliente.getCriadoEm()).isEqualTo(criadoEmOriginal);
        verify(cliente).atualizarNome("Carlos Alberto Lima");
        verify(cliente, never()).reativar();
        verify(cliente, never()).atualizar(any(), any());
        verify(cliente, never()).atualizarEmail(any());
        verify(repository).findById(2L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve manter comportamento idempotente quando o nome informado for igual ao atual (AC-4)")
    void deveTratarAtualizacaoComMesmoNomeDeFormaIdempotente() {
        Instant criadoEmOriginal = Instant.parse("2026-01-10T10:00:00Z");
        Cliente cliente = criarCliente(1L, "Maria Silva", "maria@exemplo.com", criadoEmOriginal, false);

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(1L, new ClienteNomeRequest("Maria Silva"));

        assertThat(resposta.nome()).isEqualTo("Maria Silva");
        assertThat(resposta.email()).isEqualTo("maria@exemplo.com");
        assertThat(resposta.ativo()).isTrue();
        assertThat(resposta.criadoEm()).isEqualTo(criadoEmOriginal);
        assertThat(cliente.getNome()).isEqualTo("Maria Silva");
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve manter comportamento idempotente quando o nome equivalente possuir espaços nas extremidades (AC-4)")
    void deveTratarAtualizacaoComNomeEquivalenteAposTrimDeFormaIdempotente() {
        Instant criadoEmOriginal = Instant.parse("2026-01-10T10:00:00Z");
        Cliente cliente = criarCliente(1L, "Maria Silva", "maria@exemplo.com", criadoEmOriginal, false);

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(1L, new ClienteNomeRequest("  Maria Silva  "));

        assertThat(resposta.nome()).isEqualTo("Maria Silva");
        assertThat(resposta.email()).isEqualTo("maria@exemplo.com");
        assertThat(resposta.ativo()).isTrue();
        assertThat(resposta.criadoEm()).isEqualTo(criadoEmOriginal);
        assertThat(cliente.getNome()).isEqualTo("Maria Silva");
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve aceitar atualização com exatamente 2 caracteres úteis no limite mínimo (AC-5)")
    void deveAceitarNomeNoLimiteMinimoDe2CaracteresUteis() {
        Instant criadoEmOriginal = Instant.parse("2026-01-10T10:00:00Z");
        Cliente cliente = criarCliente(1L, "Ana Souza", "ana.souza@exemplo.com", criadoEmOriginal, false);

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(1L, new ClienteNomeRequest("  Li  "));

        assertThat(resposta.nome()).isEqualTo("Li");
        assertThat(cliente.getNome()).isEqualTo("Li");
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve aceitar atualização com exatamente 120 caracteres úteis no limite máximo (AC-5)")
    void deveAceitarNomeNoLimiteMaximoDe120CaracteresUteis() {
        String nome120 = "A".repeat(120);
        Instant criadoEmOriginal = Instant.parse("2026-01-10T10:00:00Z");
        Cliente cliente = criarCliente(1L, "Ana Souza", "ana.souza@exemplo.com", criadoEmOriginal, false);

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.atualizarNome(1L, new ClienteNomeRequest("  " + nome120 + "  "));

        assertThat(resposta.nome()).hasSize(120).isEqualTo(nome120);
        assertThat(cliente.getNome()).isEqualTo(nome120);
        verify(repository).findById(1L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve lançar ClienteNaoEncontradoException apenas com id quando cliente não existir (AC-6)")
    void deveLancarClienteNaoEncontradoExceptionQuandoClienteNaoExistir() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizarNome(999L, new ClienteNomeRequest("Maria Silva")))
                .isInstanceOf(ClienteNaoEncontradoException.class)
                .hasMessage("Cliente 999 não encontrado");

        verify(repository).findById(999L);
        verifyNoMoreInteractions(repository);
    }

    private static Cliente criarCliente(Long id, String nome, String email, Instant criadoEm, boolean comSpy) {
        return criarCliente(id, nome, email, criadoEm, true, comSpy);
    }

    private static Cliente criarClienteInativo(Long id, String nome, String email, Instant criadoEm, boolean comSpy) {
        return criarCliente(id, nome, email, criadoEm, false, comSpy);
    }

    private static Cliente criarCliente(
            Long id, String nome, String email, Instant criadoEm, boolean ativo, boolean comSpy) {
        Cliente instancia = new Cliente(nome, email);
        ReflectionTestUtils.setField(instancia, "id", id);
        ReflectionTestUtils.setField(instancia, "criadoEm", criadoEm);
        if (!ativo) {
            instancia.inativar();
        }
        return comSpy ? spy(instancia) : instancia;
    }
}
