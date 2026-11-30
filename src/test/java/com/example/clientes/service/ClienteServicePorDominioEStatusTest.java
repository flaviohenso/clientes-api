package com.example.clientes.service;

import com.example.clientes.domain.Cliente;
import com.example.clientes.dto.ClienteResponse;
import com.example.clientes.dto.ClienteStatusRequest;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.repository.ClienteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServicePorDominioEStatusTest {

    @Mock
    private ClienteRepository repository;

    @InjectMocks
    private ClienteService service;

    @Test
    @DisplayName("Deve listar clientes por domínio sem filtro ativo normalizando caixa e prefixando '@' (AC-1)")
    void deveListarPorDominioSemFiltroAtivoNormalizandoCaixa() {
        Pageable pageable = PageRequest.of(0, 20);
        Cliente ana = new Cliente("Ana", "ana@empresa.com");
        Cliente bruno = new Cliente("Bruno", "bruno@empresa.com");
        bruno.inativar();
        Page<Cliente> page = new PageImpl<>(List.of(ana, bruno), pageable, 2);

        when(repository.findByEmailEndingWithIgnoreCase("@empresa.com", pageable)).thenReturn(page);

        Page<ClienteResponse> resultado = service.listarPorDominio("EMPRESA.COM", null, pageable);

        assertThat(resultado.getTotalElements()).isEqualTo(2);
        assertThat(resultado.getContent()).extracting(ClienteResponse::email)
                .containsExactly("ana@empresa.com", "bruno@empresa.com");
        verify(repository).findByEmailEndingWithIgnoreCase("@empresa.com", pageable);
        verify(repository, never()).findByEmailEndingWithIgnoreCaseAndAtivo(any(), any(), any());
    }

    @Test
    @DisplayName("Deve normalizar domínio com trim, lowercase e remoção de '@' inicial filtrando por ativo=true (AC-2)")
    void deveNormalizarDominioComEspacosEArrobaInicialFiltrandoPorAtivoTrue() {
        Pageable pageable = PageRequest.of(0, 10);
        Cliente ana = new Cliente("Ana", "ana@empresa.com");
        Page<Cliente> page = new PageImpl<>(List.of(ana), pageable, 1);

        when(repository.findByEmailEndingWithIgnoreCaseAndAtivo("@empresa.com", true, pageable)).thenReturn(page);

        Page<ClienteResponse> resultado = service.listarPorDominio("  @Empresa.com  ", true, pageable);

        assertThat(resultado.getContent()).hasSize(1);
        assertThat(resultado.getContent().getFirst().ativo()).isTrue();
        verify(repository).findByEmailEndingWithIgnoreCaseAndAtivo("@empresa.com", true, pageable);
    }

    @Test
    @DisplayName("Deve listar clientes por domínio filtrando por ativo=false (AC-3)")
    void deveListarPorDominioFiltrandoPorAtivoFalse() {
        Pageable pageable = PageRequest.of(0, 10);
        Cliente bruno = new Cliente("Bruno", "bruno@empresa.com");
        bruno.inativar();
        Page<Cliente> page = new PageImpl<>(List.of(bruno), pageable, 1);

        when(repository.findByEmailEndingWithIgnoreCaseAndAtivo("@empresa.com", false, pageable)).thenReturn(page);

        Page<ClienteResponse> resultado = service.listarPorDominio("empresa.com", false, pageable);

        assertThat(resultado.getContent()).hasSize(1);
        assertThat(resultado.getContent().getFirst().ativo()).isFalse();
        verify(repository).findByEmailEndingWithIgnoreCaseAndAtivo("@empresa.com", false, pageable);
    }

    @Test
    @DisplayName("Deve retornar página vazia quando domínio não possuir clientes (AC-4)")
    void deveRetornarPaginaVaziaParaDominioSemClientes() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Cliente> vazia = new PageImpl<>(List.of(), pageable, 0);

        when(repository.findByEmailEndingWithIgnoreCase("@inexistente.org", pageable)).thenReturn(vazia);

        Page<ClienteResponse> resultado = service.listarPorDominio("inexistente.org", null, pageable);

        assertThat(resultado.isEmpty()).isTrue();
        assertThat(resultado.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Deve aplicar clamp limitando size a no máximo 100 registros preservando page e sort (AC-6)")
    void deveAplicarClampQuandoSizeExceder100() {
        Sort sort = Sort.by(Sort.Direction.ASC, "nome");
        Pageable pageableSolicitado = PageRequest.of(2, 150, sort);
        Pageable pageableEsperado = PageRequest.of(2, 100, sort);
        Page<Cliente> vazia = new PageImpl<>(List.of(), pageableEsperado, 0);

        when(repository.findByEmailEndingWithIgnoreCase(eq("@empresa.com"), any(Pageable.class))).thenReturn(vazia);

        Page<ClienteResponse> resultado = service.listarPorDominio("empresa.com", null, pageableSolicitado);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByEmailEndingWithIgnoreCase(eq("@empresa.com"), captor.capture());

        Pageable pageableAplicado = captor.getValue();
        assertThat(pageableAplicado.getPageNumber()).isEqualTo(2);
        assertThat(pageableAplicado.getPageSize()).isEqualTo(100);
        assertThat(pageableAplicado.getSort()).isEqualTo(sort);
        assertThat(resultado.getSize()).isEqualTo(100);
    }

    @Test
    @DisplayName("Deve aplicar paginação padrão PageRequest.of(0, 20) quando Pageable for unpaged")
    void deveAplicarPaginacaoPadraoQuandoUnpaged() {
        Pageable esperadopageable = PageRequest.of(0, 20);
        Page<Cliente> vazia = new PageImpl<>(List.of(), esperadopageable, 0);

        when(repository.findByEmailEndingWithIgnoreCase("@empresa.com", esperadopageable)).thenReturn(vazia);

        Page<ClienteResponse> resultado = service.listarPorDominio("empresa.com", null, Pageable.unpaged());

        assertThat(resultado.getSize()).isEqualTo(20);
        verify(repository).findByEmailEndingWithIgnoreCase("@empresa.com", esperadopageable);
    }

    @Test
    @DisplayName("Deve alterar status de cliente ativo para inativo quando ativo=false (AC-7)")
    void deveAlterarStatusDeAtivoParaInativo() {
        Cliente cliente = new Cliente("Ana", "ana@empresa.com");
        assertThat(cliente.isAtivo()).isTrue();

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.alterarStatus(1L, new ClienteStatusRequest(false));

        assertThat(resposta.ativo()).isFalse();
        assertThat(cliente.isAtivo()).isFalse();
        verify(repository).findById(1L);
    }

    @Test
    @DisplayName("Deve manter status inativo de forma idempotente quando cliente já estiver inativo e receber ativo=false (AC-8)")
    void deveManterStatusInativoDeFormaIdempotente() {
        Cliente cliente = new Cliente("Ana", "ana@empresa.com");
        cliente.inativar();
        assertThat(cliente.isAtivo()).isFalse();

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse resposta = service.alterarStatus(1L, new ClienteStatusRequest(false));

        assertThat(resposta.ativo()).isFalse();
        assertThat(cliente.isAtivo()).isFalse();
        verify(repository).findById(1L);
    }

    @Test
    @DisplayName("Deve alterar status de cliente inativo para ativo quando ativo=true e ser idempotente se já ativo (AC-9)")
    void deveAlterarStatusDeInativoParaAtivoEManterIdempotenciaQuandoJaAtivo() {
        Cliente cliente = new Cliente("Ana", "ana@empresa.com");
        cliente.inativar();
        assertThat(cliente.isAtivo()).isFalse();

        when(repository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse primeiraResposta = service.alterarStatus(1L, new ClienteStatusRequest(true));
        ClienteResponse segundaResposta = service.alterarStatus(1L, new ClienteStatusRequest(true));

        assertThat(primeiraResposta.ativo()).isTrue();
        assertThat(segundaResposta.ativo()).isTrue();
        assertThat(cliente.isAtivo()).isTrue();
    }

    @Test
    @DisplayName("Deve lançar ClienteNaoEncontradoException ao tentar alterar status de ID inexistente (AC-10)")
    void deveLancarClienteNaoEncontradoExceptionQuandoIdInexistente() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.alterarStatus(999L, new ClienteStatusRequest(true)))
                .isInstanceOf(ClienteNaoEncontradoException.class)
                .hasMessage("Cliente 999 não encontrado");
    }
}
