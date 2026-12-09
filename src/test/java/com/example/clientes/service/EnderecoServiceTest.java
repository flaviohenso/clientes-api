package com.example.clientes.service;

import com.example.clientes.domain.Cliente;
import com.example.clientes.domain.Endereco;
import com.example.clientes.dto.EnderecoRequest;
import com.example.clientes.dto.EnderecoResponse;
import com.example.clientes.exception.ClienteInativoException;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.exception.EnderecoNaoEncontradoException;
import com.example.clientes.exception.LimiteEnderecosExcedidoException;
import com.example.clientes.repository.ClienteRepository;
import com.example.clientes.repository.EnderecoRepository;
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
import org.springframework.test.util.ReflectionTestUtils;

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
class EnderecoServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private EnderecoRepository enderecoRepository;

    @InjectMocks
    private EnderecoService service;

    @Test
    @DisplayName("Deve cadastrar primeiro endereço como principal automaticamente e normalizar CEP e UF (AC-1)")
    void deveCadastrarPrimeiroEnderecoComoPrincipalNormalizandoCepEUf() {
        Cliente cliente = criarCliente(10L, true);
        EnderecoRequest request = new EnderecoRequest(
                " 01001-000 ",
                " Praça da Sé ",
                " 100 ",
                " Lado ímpar ",
                " Sé ",
                " São Paulo ",
                " sp ",
                false
        );

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.countByClienteId(10L)).thenReturn(0L);
        when(enderecoRepository.save(any(Endereco.class))).thenAnswer(inv -> {
            Endereco salvo = inv.getArgument(0);
            ReflectionTestUtils.setField(salvo, "id", 1L);
            return salvo;
        });

        EnderecoResponse resposta = service.criar(10L, request);

        assertThat(resposta.id()).isEqualTo(1L);
        assertThat(resposta.clienteId()).isEqualTo(10L);
        assertThat(resposta.cep()).isEqualTo("01001000");
        assertThat(resposta.logradouro()).isEqualTo("Praça da Sé");
        assertThat(resposta.numero()).isEqualTo("100");
        assertThat(resposta.complemento()).isEqualTo("Lado ímpar");
        assertThat(resposta.bairro()).isEqualTo("Sé");
        assertThat(resposta.cidade()).isEqualTo("São Paulo");
        assertThat(resposta.uf()).isEqualTo("SP");
        assertThat(resposta.principal()).isTrue();
        verify(enderecoRepository, never()).desmarcarPrincipalPorClienteId(any());
    }

    @Test
    @DisplayName("Deve normalizar complemento em branco para nulo ao cadastrar endereço")
    void deveNormalizarComplementoEmBrancoParaNulo() {
        Cliente cliente = criarCliente(10L, true);
        EnderecoRequest request = new EnderecoRequest(
                "01001 000",
                "Praça da Sé",
                "100",
                "   ",
                "Sé",
                "São Paulo",
                "SP",
                null
        );

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.countByClienteId(10L)).thenReturn(0L);
        when(enderecoRepository.save(any(Endereco.class))).thenAnswer(inv -> inv.getArgument(0));

        EnderecoResponse resposta = service.criar(10L, request);

        assertThat(resposta.complemento()).isNull();
        assertThat(resposta.cep()).isEqualTo("01001000");
        assertThat(resposta.principal()).isTrue();
    }

    @Test
    @DisplayName("Deve desmarcar principal anterior ao cadastrar segundo endereço com principal=true (AC-2)")
    void deveDesmarcarPrincipalAnteriorAoCadastrarSegundoEnderecoComoPrincipal() {
        Cliente cliente = criarCliente(10L, true);
        EnderecoRequest request = criarRequest("20040-020", "rj", true);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.countByClienteId(10L)).thenReturn(1L);
        when(enderecoRepository.save(any(Endereco.class))).thenAnswer(inv -> {
            Endereco salvo = inv.getArgument(0);
            ReflectionTestUtils.setField(salvo, "id", 2L);
            return salvo;
        });

        EnderecoResponse resposta = service.criar(10L, request);

        assertThat(resposta.id()).isEqualTo(2L);
        assertThat(resposta.uf()).isEqualTo("RJ");
        assertThat(resposta.principal()).isTrue();
        verify(enderecoRepository).desmarcarPrincipalPorClienteId(10L);
        verify(enderecoRepository).save(any(Endereco.class));
    }

    @Test
    @DisplayName("Não deve desmarcar principal anterior ao cadastrar segundo endereço com principal=false")
    void naoDeveDesmarcarPrincipalAnteriorAoCadastrarSegundoEnderecoNaoPrincipal() {
        Cliente cliente = criarCliente(10L, true);
        EnderecoRequest request = criarRequest("20040-020", "RJ", false);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.countByClienteId(10L)).thenReturn(1L);
        when(enderecoRepository.save(any(Endereco.class))).thenAnswer(inv -> inv.getArgument(0));

        EnderecoResponse resposta = service.criar(10L, request);

        assertThat(resposta.principal()).isFalse();
        verify(enderecoRepository, never()).desmarcarPrincipalPorClienteId(any());
    }

    @Test
    @DisplayName("Deve definir endereço como principal desmarcando o principal anterior (AC-3)")
    void deveDefinirEnderecoComoPrincipalDesmarcandoAnterior() {
        Cliente cliente = criarCliente(10L, true);
        Endereco endereco = criarEndereco(2L, 10L, "RJ", false);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.findByIdAndClienteId(2L, 10L)).thenReturn(Optional.of(endereco));
        when(enderecoRepository.save(endereco)).thenReturn(endereco);

        EnderecoResponse resposta = service.definirPrincipal(10L, 2L);

        assertThat(resposta.id()).isEqualTo(2L);
        assertThat(resposta.principal()).isTrue();
        verify(enderecoRepository).desmarcarPrincipalPorClienteId(10L);
        verify(enderecoRepository).save(endereco);
    }

    @Test
    @DisplayName("Deve manter idempotência ao definir como principal um endereço que já é principal (AC-3)")
    void deveSerIdempotenteQuandoEnderecoJaForPrincipal() {
        Cliente cliente = criarCliente(10L, true);
        Endereco endereco = criarEndereco(2L, 10L, "RJ", true);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.findByIdAndClienteId(2L, 10L)).thenReturn(Optional.of(endereco));

        EnderecoResponse resposta = service.definirPrincipal(10L, 2L);

        assertThat(resposta.id()).isEqualTo(2L);
        assertThat(resposta.principal()).isTrue();
        verify(enderecoRepository, never()).desmarcarPrincipalPorClienteId(any());
        verify(enderecoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar ClienteInativoException ao criar endereço para cliente inativo (AC-4)")
    void deveRejeitarCriacaoParaClienteInativo() {
        Cliente clienteInativo = criarCliente(20L, false);
        EnderecoRequest request = criarRequest("01001-000", "SP", false);

        when(clienteRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(clienteInativo));

        assertThatThrownBy(() -> service.criar(20L, request))
                .isInstanceOf(ClienteInativoException.class);

        verify(enderecoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar ClienteInativoException ao definir principal para cliente inativo (AC-4)")
    void deveRejeitarDefinirPrincipalParaClienteInativo() {
        Cliente clienteInativo = criarCliente(20L, false);

        when(clienteRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(clienteInativo));

        assertThatThrownBy(() -> service.definirPrincipal(20L, 1L))
                .isInstanceOf(ClienteInativoException.class);

        verify(enderecoRepository, never()).findByIdAndClienteId(any(), any());
    }

    @Test
    @DisplayName("Deve permitir remoção de endereço para cliente inativo (AC-4)")
    void devePermitirRemocaoParaClienteInativo() {
        Cliente clienteInativo = criarCliente(20L, false);
        Endereco endereco = criarEndereco(1L, 20L, "SP", false);

        when(clienteRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(clienteInativo));
        when(enderecoRepository.findByIdAndClienteId(1L, 20L)).thenReturn(Optional.of(endereco));

        service.remover(20L, 1L);

        verify(enderecoRepository).delete(endereco);
        verify(enderecoRepository).flush();
        verify(enderecoRepository, never()).findFirstByClienteIdOrderByIdDesc(any());
    }

    @Test
    @DisplayName("Deve lançar LimiteEnderecosExcedidoException ao tentar cadastrar 11º endereço (AC-5)")
    void deveRejeitarCadastroQuandoLimiteDe10EnderecosForAtingido() {
        Cliente cliente = criarCliente(10L, true);
        EnderecoRequest request = criarRequest("01001-000", "SP", false);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.countByClienteId(10L)).thenReturn(10L);

        assertThatThrownBy(() -> service.criar(10L, request))
                .isInstanceOf(LimiteEnderecosExcedidoException.class);

        verify(enderecoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar EnderecoNaoEncontradoException ao definir principal de endereço de outro cliente (AC-6)")
    void deveProtegerContraBolaAoDefinirPrincipal() {
        Cliente clienteB = criarCliente(20L, true);

        when(clienteRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(clienteB));
        when(enderecoRepository.findByIdAndClienteId(1L, 20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.definirPrincipal(20L, 1L))
                .isInstanceOf(EnderecoNaoEncontradoException.class);

        verify(enderecoRepository, never()).desmarcarPrincipalPorClienteId(any());
        verify(enderecoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar EnderecoNaoEncontradoException ao remover endereço de outro cliente (AC-6)")
    void deveProtegerContraBolaAoRemover() {
        Cliente clienteB = criarCliente(20L, true);

        when(clienteRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(clienteB));
        when(enderecoRepository.findByIdAndClienteId(1L, 20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remover(20L, 1L))
                .isInstanceOf(EnderecoNaoEncontradoException.class);

        verify(enderecoRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Deve promover endereço remanescente de maior id ao remover endereço principal (AC-7)")
    void devePromoverMaiorIdRemanescenteAoRemoverPrincipal() {
        Cliente cliente = criarCliente(10L, true);
        Endereco principal = criarEndereco(100L, 10L, "SP", true);
        Endereco remanescente = criarEndereco(105L, 10L, "RJ", false);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.findByIdAndClienteId(100L, 10L)).thenReturn(Optional.of(principal));
        when(enderecoRepository.findFirstByClienteIdOrderByIdDesc(10L)).thenReturn(Optional.of(remanescente));
        when(enderecoRepository.save(remanescente)).thenReturn(remanescente);

        service.remover(10L, 100L);

        assertThat(remanescente.isPrincipal()).isTrue();
        verify(enderecoRepository).delete(principal);
        verify(enderecoRepository).flush();
        verify(enderecoRepository).findFirstByClienteIdOrderByIdDesc(10L);
        verify(enderecoRepository).save(remanescente);
    }

    @Test
    @DisplayName("Deve remover único endereço principal sem erro quando não houver remanescentes (AC-8)")
    void deveRemoverUnicoEnderecoPrincipalSemErro() {
        Cliente cliente = criarCliente(10L, true);
        Endereco unico = criarEndereco(100L, 10L, "SP", true);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));
        when(enderecoRepository.findByIdAndClienteId(100L, 10L)).thenReturn(Optional.of(unico));
        when(enderecoRepository.findFirstByClienteIdOrderByIdDesc(10L)).thenReturn(Optional.empty());

        service.remover(10L, 100L);

        verify(enderecoRepository).delete(unico);
        verify(enderecoRepository).flush();
        verify(enderecoRepository).findFirstByClienteIdOrderByIdDesc(10L);
        verify(enderecoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve listar endereços filtrados por UF normalizada com clamp de size em [1, 50] (AC-9)")
    void deveListarEnderecosFiltrandoPorUfComClampDeSize() {
        Endereco endereco = criarEndereco(1L, 10L, "SP", true);
        Pageable solicitado = PageRequest.of(0, 100);

        when(clienteRepository.existsById(10L)).thenReturn(true);
        when(enderecoRepository.findByClienteIdAndUf(eq(10L), eq("SP"), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(endereco), inv.getArgument(2), 1));

        Page<EnderecoResponse> pagina = service.listar(10L, " sp ", solicitado);

        assertThat(pagina.getContent()).hasSize(1);
        assertThat(pagina.getContent().getFirst().uf()).isEqualTo("SP");

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(enderecoRepository).findByClienteIdAndUf(eq(10L), eq("SP"), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(50);
        assertThat(pageableCaptor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    @DisplayName("Deve listar todos os endereços com size padrão 20 e sort id,asc quando pageable for nulo ou unpaged (AC-9)")
    void deveListarEnderecosComDefaultsDePaginacao() {
        Endereco endereco = criarEndereco(1L, 10L, "SP", true);

        when(clienteRepository.existsById(10L)).thenReturn(true);
        when(enderecoRepository.findByClienteId(eq(10L), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(endereco), inv.getArgument(1), 1));

        Page<EnderecoResponse> pagina = service.listar(10L, null, Pageable.unpaged());

        assertThat(pagina.getContent()).hasSize(1);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(enderecoRepository).findByClienteId(eq(10L), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageableCaptor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    @DisplayName("Deve rejeitar UF inválida na listagem (AC-9)")
    void deveRejeitarUfInvalidaNaListagem() {
        when(clienteRepository.existsById(10L)).thenReturn(true);

        assertThatThrownBy(() -> service.listar(10L, "XX", PageRequest.of(0, 10)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UF inválida");

        verify(enderecoRepository, never()).findByClienteIdAndUf(any(), any(), any());
    }

    @Test
    @DisplayName("Deve rejeitar CEP inválido ao cadastrar endereço (AC-10)")
    void deveRejeitarCepInvalidoAoCadastrar() {
        Cliente cliente = criarCliente(10L, true);
        EnderecoRequest request = criarRequest("01001-00A", "SP", false);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));

        assertThatThrownBy(() -> service.criar(10L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CEP inválido");

        verify(enderecoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve rejeitar UF inválida ao cadastrar endereço (AC-10)")
    void deveRejeitarUfInvalidaAoCadastrar() {
        Cliente cliente = criarCliente(10L, true);
        EnderecoRequest request = criarRequest("01001-000", "ZZ", false);

        when(clienteRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(cliente));

        assertThatThrownBy(() -> service.criar(10L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UF inválida");

        verify(enderecoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar ClienteNaoEncontradoException para cliente inexistente nos 4 métodos (AC-10)")
    void deveLancarClienteNaoEncontradoNosQuatroMetodos() {
        when(clienteRepository.existsById(99999L)).thenReturn(false);
        when(clienteRepository.findByIdForUpdate(99999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listar(99999L, null, PageRequest.of(0, 10)))
                .isInstanceOf(ClienteNaoEncontradoException.class);
        assertThatThrownBy(() -> service.criar(99999L, criarRequest("01001-000", "SP", false)))
                .isInstanceOf(ClienteNaoEncontradoException.class);
        assertThatThrownBy(() -> service.definirPrincipal(99999L, 1L))
                .isInstanceOf(ClienteNaoEncontradoException.class);
        assertThatThrownBy(() -> service.remover(99999L, 1L))
                .isInstanceOf(ClienteNaoEncontradoException.class);
    }

    private Cliente criarCliente(Long id, boolean ativo) {
        Cliente cliente = new Cliente("Cliente Teste", "cliente@exemplo.com");
        ReflectionTestUtils.setField(cliente, "id", id);
        if (!ativo) {
            cliente.inativar();
        }
        return cliente;
    }

    private Endereco criarEndereco(Long id, Long clienteId, String uf, boolean principal) {
        Endereco endereco = new Endereco(
                clienteId,
                "01001000",
                "Praça da Sé",
                "100",
                "Lado ímpar",
                "Sé",
                "São Paulo",
                uf,
                principal
        );
        ReflectionTestUtils.setField(endereco, "id", id);
        return endereco;
    }

    private EnderecoRequest criarRequest(String cep, String uf, Boolean principal) {
        return new EnderecoRequest(
                cep,
                "Praça da Sé",
                "100",
                "Lado ímpar",
                "Sé",
                "São Paulo",
                uf,
                principal
        );
    }
}
