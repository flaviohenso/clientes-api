package com.example.clientes.repository;

import com.example.clientes.domain.Cliente;
import com.example.clientes.domain.Endereco;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EnderecoRepositoryTest {

    @Autowired
    private EnderecoRepository enderecoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    private Cliente clienteA;
    private Cliente clienteB;

    @BeforeEach
    void setUp() {
        enderecoRepository.deleteAll();
        clienteRepository.deleteAll();
        clienteA = clienteRepository.save(new Cliente("Cliente A", "clientea@exemplo.com"));
        clienteB = clienteRepository.save(new Cliente("Cliente B", "clienteb@exemplo.com"));
    }

    @Test
    @DisplayName("Deve paginar endereços isolados por clienteId")
    void devePaginarEnderecosPorClienteId() {
        Endereco e1 = enderecoRepository.save(criarEndereco(clienteA.getId(), "01001000", "SP", true));
        Endereco e2 = enderecoRepository.save(criarEndereco(clienteA.getId(), "20040020", "RJ", false));
        enderecoRepository.save(criarEndereco(clienteB.getId(), "30130010", "MG", true));

        Page<Endereco> pagina = enderecoRepository.findByClienteId(
                clienteA.getId(), PageRequest.of(0, 10, Sort.by("id").ascending()));

        assertThat(pagina.getTotalElements()).isEqualTo(2);
        assertThat(pagina.getContent())
                .extracting(Endereco::getId)
                .containsExactly(e1.getId(), e2.getId());
    }

    @Test
    @DisplayName("Deve filtrar endereços por clienteId e UF (AC-9)")
    void deveFiltrarEnderecosPorClienteIdEUf() {
        Endereco sp = enderecoRepository.save(criarEndereco(clienteA.getId(), "01001000", "SP", true));
        enderecoRepository.save(criarEndereco(clienteA.getId(), "20040020", "RJ", false));
        enderecoRepository.save(criarEndereco(clienteB.getId(), "01002000", "SP", true));

        Page<Endereco> pagina = enderecoRepository.findByClienteIdAndUf(
                clienteA.getId(), "SP", PageRequest.of(0, 10));

        assertThat(pagina.getContent()).hasSize(1);
        assertThat(pagina.getContent().getFirst().getId()).isEqualTo(sp.getId());
        assertThat(pagina.getContent().getFirst().getUf()).isEqualTo("SP");
    }

    @Test
    @DisplayName("Deve encontrar endereço apenas quando pertencer ao cliente informado (AC-6)")
    void deveBuscarEnderecoValidandoPropriedadeDoCliente() {
        Endereco enderecoA = enderecoRepository.save(criarEndereco(clienteA.getId(), "01001000", "SP", true));

        Optional<Endereco> encontrado = enderecoRepository.findByIdAndClienteId(enderecoA.getId(), clienteA.getId());
        Optional<Endereco> outroCliente = enderecoRepository.findByIdAndClienteId(enderecoA.getId(), clienteB.getId());

        assertThat(encontrado).isPresent();
        assertThat(encontrado.get().getId()).isEqualTo(enderecoA.getId());
        assertThat(outroCliente).isEmpty();
    }

    @Test
    @DisplayName("Deve contar endereços por clienteId (AC-5)")
    void deveContarEnderecosPorClienteId() {
        enderecoRepository.save(criarEndereco(clienteA.getId(), "01001000", "SP", true));
        enderecoRepository.save(criarEndereco(clienteA.getId(), "20040020", "RJ", false));
        enderecoRepository.save(criarEndereco(clienteB.getId(), "30130010", "MG", true));

        assertThat(enderecoRepository.countByClienteId(clienteA.getId())).isEqualTo(2);
        assertThat(enderecoRepository.countByClienteId(clienteB.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("Deve desmarcar principal apenas para o cliente informado (AC-2, AC-3)")
    void deveDesmarcarPrincipalPorClienteId() {
        Endereco principalA = enderecoRepository.save(criarEndereco(clienteA.getId(), "01001000", "SP", true));
        Endereco secundarioA = enderecoRepository.save(criarEndereco(clienteA.getId(), "20040020", "RJ", false));
        Endereco principalB = enderecoRepository.save(criarEndereco(clienteB.getId(), "30130010", "MG", true));

        int atualizados = enderecoRepository.desmarcarPrincipalPorClienteId(clienteA.getId());

        assertThat(atualizados).isEqualTo(1);
        assertThat(enderecoRepository.findById(principalA.getId())).get().extracting(Endereco::isPrincipal).isEqualTo(false);
        assertThat(enderecoRepository.findById(secundarioA.getId())).get().extracting(Endereco::isPrincipal).isEqualTo(false);
        assertThat(enderecoRepository.findById(principalB.getId())).get().extracting(Endereco::isPrincipal).isEqualTo(true);
    }

    @Test
    @DisplayName("Deve retornar endereço remanescente de maior id para promoção a principal (AC-7, AC-8)")
    void deveBuscarEnderecoDeMaiorIdPorClienteId() {
        Endereco e1 = enderecoRepository.save(criarEndereco(clienteA.getId(), "01001000", "SP", true));
        Endereco e2 = enderecoRepository.save(criarEndereco(clienteA.getId(), "20040020", "RJ", false));
        enderecoRepository.save(criarEndereco(clienteB.getId(), "30130010", "MG", true));

        Optional<Endereco> maiorAntes = enderecoRepository.findFirstByClienteIdOrderByIdDesc(clienteA.getId());
        assertThat(maiorAntes).isPresent();
        assertThat(maiorAntes.get().getId()).isEqualTo(e2.getId());

        enderecoRepository.delete(e1);
        enderecoRepository.delete(e2);

        assertThat(enderecoRepository.findFirstByClienteIdOrderByIdDesc(clienteA.getId())).isEmpty();
    }

    @Test
    @DisplayName("Deve remover endereços em cascata ao excluir cliente fisicamente")
    void deveRemoverEnderecosEmCascataAoExcluirCliente() {
        enderecoRepository.save(criarEndereco(clienteA.getId(), "01001000", "SP", true));
        enderecoRepository.flush();

        clienteRepository.delete(clienteA);
        clienteRepository.flush();

        assertThat(enderecoRepository.countByClienteId(clienteA.getId())).isZero();
    }

    private Endereco criarEndereco(Long clienteId, String cep, String uf, boolean principal) {
        return new Endereco(
                clienteId,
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
