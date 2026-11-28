package com.example.clientes.service;

import com.example.clientes.domain.Cliente;
import com.example.clientes.dto.ClienteReativacaoLoteRequest;
import com.example.clientes.dto.ClienteReativacaoLoteResponse;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.repository.ClienteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceReativarLoteTest {

    @Mock
    private ClienteRepository repository;

    @InjectMocks
    private ClienteService service;

    private static Cliente criarCliente(Long id, String nome, String email, boolean ativo) {
        Cliente cliente = new Cliente(nome, email);
        if (!ativo) {
            cliente.inativar();
        }
        ReflectionTestUtils.setField(cliente, "id", id);
        return cliente;
    }

    @Test
    @DisplayName("Deve reativar clientes inativos e manter ativos em lote misto retornando total e IDs")
    void deveReativarClientesEmLoteComStatusMistos() {
        Cliente c1 = criarCliente(1L, "Ana", "ana@exemplo.com", false);
        Cliente c2 = criarCliente(2L, "Bruno", "bruno@exemplo.com", true);
        Cliente c3 = criarCliente(3L, "Carla", "carla@exemplo.com", false);

        List<Long> ids = List.of(1L, 2L, 3L);
        when(repository.findAllById(ids)).thenReturn(List.of(c1, c2, c3));

        ClienteReativacaoLoteResponse response = service.reativarEmLote(new ClienteReativacaoLoteRequest(ids));

        assertEquals(3, response.totalProcessados());
        assertEquals(List.of(1L, 2L, 3L), response.idsReativados());
        assertTrue(c1.isAtivo());
        assertTrue(c2.isAtivo());
        assertTrue(c3.isAtivo());

        verify(repository, times(1)).findAllById(ids);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve manter idempotência quando todos os clientes informados já estiverem ativos")
    void deveSerIdempotenteQuandoTodosClientesJaEstiveremAtivos() {
        Cliente c10 = criarCliente(10L, "Diego", "diego@exemplo.com", true);
        Cliente c11 = criarCliente(11L, "Elena", "elena@exemplo.com", true);

        List<Long> ids = List.of(10L, 11L);
        when(repository.findAllById(ids)).thenReturn(List.of(c10, c11));

        ClienteReativacaoLoteRequest request = new ClienteReativacaoLoteRequest(ids);
        ClienteReativacaoLoteResponse primeiraResposta = service.reativarEmLote(request);
        ClienteReativacaoLoteResponse segundaResposta = service.reativarEmLote(request);

        assertEquals(2, primeiraResposta.totalProcessados());
        assertEquals(List.of(10L, 11L), primeiraResposta.idsReativados());
        assertEquals(2, segundaResposta.totalProcessados());
        assertEquals(List.of(10L, 11L), segundaResposta.idsReativados());
        assertTrue(c10.isAtivo());
        assertTrue(c11.isAtivo());

        verify(repository, times(2)).findAllById(ids);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve desduplicar IDs preservando a ordem da primeira ocorrência antes de consultar o repositório")
    void deveDesduplicarIdsPreservandoOrdemDaPrimeiraOcorrencia() {
        Cliente c1 = criarCliente(1L, "Ana", "ana@exemplo.com", false);
        Cliente c2 = criarCliente(2L, "Bruno", "bruno@exemplo.com", false);
        Cliente c3 = criarCliente(3L, "Carla", "carla@exemplo.com", false);

        List<Long> idsEntrada = List.of(3L, 1L, 3L, 2L, 1L);
        List<Long> idsUnicosEsperados = List.of(3L, 1L, 2L);
        when(repository.findAllById(idsUnicosEsperados)).thenReturn(List.of(c1, c2, c3));

        ClienteReativacaoLoteResponse response = service.reativarEmLote(new ClienteReativacaoLoteRequest(idsEntrada));

        assertEquals(3, response.totalProcessados());
        assertEquals(idsUnicosEsperados, response.idsReativados());
        assertTrue(c1.isAtivo());
        assertTrue(c2.isAtivo());
        assertTrue(c3.isAtivo());

        verify(repository, times(1)).findAllById(idsUnicosEsperados);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve reativar lote com 100 clientes em chamada única a findAllById preservando ordem")
    void deveReativarLoteCom100ClientesEmChamadaUnica() {
        List<Long> ids = LongStream.rangeClosed(1, 100).boxed().toList();
        List<Cliente> clientes = ids.stream()
                .map(id -> criarCliente(id, "Cliente " + id, "cliente" + id + "@exemplo.com", id % 2 == 0))
                .toList();

        when(repository.findAllById(ids)).thenReturn(clientes);

        ClienteReativacaoLoteResponse response = service.reativarEmLote(new ClienteReativacaoLoteRequest(ids));

        assertEquals(100, response.totalProcessados());
        assertEquals(ids, response.idsReativados());
        assertTrue(clientes.stream().allMatch(Cliente::isAtivo));

        verify(repository, times(1)).findAllById(ids);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve lançar ClienteNaoEncontradoException e não alterar nenhum cliente quando faltar ao menos um ID")
    void deveLancarExcecaoENaoAlterarNenhumClienteQuandoFaltarAlgumId() {
        Cliente c1 = spy(criarCliente(1L, "Ana", "ana@exemplo.com", false));
        Cliente c2 = spy(criarCliente(2L, "Bruno", "bruno@exemplo.com", true));

        List<Long> ids = List.of(1L, 2L, 999L);
        when(repository.findAllById(ids)).thenReturn(List.of(c1, c2));

        ClienteReativacaoLoteRequest request = new ClienteReativacaoLoteRequest(ids);
        assertThrows(ClienteNaoEncontradoException.class, () -> service.reativarEmLote(request));

        assertFalse(c1.isAtivo());
        assertTrue(c2.isAtivo());
        verify(c1, never()).reativar();
        verify(c2, never()).reativar();

        verify(repository, times(1)).findAllById(ids);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("Deve lançar ClienteNaoEncontradoException sem mutação quando houver IDs duplicados e algum inexistente")
    void deveLancarExcecaoSemMutacaoComIdsDuplicadosEIdInexistente() {
        Cliente c1 = spy(criarCliente(1L, "Ana", "ana@exemplo.com", false));

        List<Long> idsEntrada = List.of(999L, 1L, 999L);
        List<Long> idsUnicos = List.of(999L, 1L);
        when(repository.findAllById(idsUnicos)).thenReturn(List.of(c1));

        ClienteReativacaoLoteRequest request = new ClienteReativacaoLoteRequest(idsEntrada);
        assertThrows(ClienteNaoEncontradoException.class, () -> service.reativarEmLote(request));

        assertFalse(c1.isAtivo());
        verify(c1, never()).reativar();

        verify(repository, times(1)).findAllById(idsUnicos);
        verifyNoMoreInteractions(repository);
    }
}
