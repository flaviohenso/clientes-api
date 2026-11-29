package com.example.clientes;

import com.example.clientes.domain.Cliente;
import com.example.clientes.repository.ClienteRepository;
import com.example.clientes.service.ClienteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ClientePorEmailEResumoIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ClienteRepository repository;

    @Autowired
    private ClienteService service;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    private Cliente salvarAtivo(String nome, String email) {
        Cliente salvo = repository.save(new Cliente(nome, email));
        return repository.findById(salvo.getId()).orElseThrow();
    }

    private Cliente salvarInativo(String nome, String email) {
        Cliente salvo = repository.save(new Cliente(nome, email));
        service.inativar(salvo.getId());
        return repository.findById(salvo.getId()).orElseThrow();
    }

    @Test
    @DisplayName("AC-1: Deve retornar 200 OK com dados completos para cliente ativo buscando com %20MARIA@EMPRESA.COM%20")
    void deveBuscarClienteAtivoPorEmailComUrlEncodingTrimECaseInsensitive() throws Exception {
        Cliente maria = salvarAtivo("Maria Silva", "maria@empresa.com");

        mvc.perform(get(URI.create("/api/v1/clientes/por-email?email=%20MARIA@EMPRESA.COM%20")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(maria.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(maria.getCriadoEm().toString()));
    }

    @Test
    @DisplayName("AC-2: Deve retornar 200 OK com ativo=false para cliente inativo cadastrado")
    void deveBuscarClienteInativoPorEmailRetornandoDadosCompletos() throws Exception {
        Cliente inativo = salvarInativo("João Inativo", "inativo@empresa.com");

        mvc.perform(get("/api/v1/clientes/por-email").param("email", "inativo@empresa.com"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(inativo.getId()))
                .andExpect(jsonPath("$.nome").value("João Inativo"))
                .andExpect(jsonPath("$.email").value("inativo@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(inativo.getCriadoEm().toString()));
    }

    @Test
    @DisplayName("AC-3: Deve retornar 404 ProblemDetail sem expor e-mail completo no detail nem em logs quando não existir")
    void deveRetornar404ProblemDetailSemExporPiiEmDetailOuLogs(CapturedOutput output) throws Exception {
        salvarAtivo("Maria Silva", "maria@empresa.com");
        String emailInexistente = "naoexiste@empresa.com";

        MvcResult result = mvc.perform(get("/api/v1/clientes/por-email").param("email", emailInexistente))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain(emailInexistente);
        assertThat(output.getAll()).doesNotContain(emailInexistente);
    }

    @Test
    @DisplayName("AC-4: Deve retornar 400 ProblemDetail para email ausente, vazio ou apenas espaços (%20%20)")
    void deveRetornar400ProblemDetailParaEmailAusenteVazioOuEspacos() throws Exception {
        mvc.perform(get("/api/v1/clientes/por-email"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());

        mvc.perform(get("/api/v1/clientes/por-email").param("email", ""))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());

        mvc.perform(get(URI.create("/api/v1/clientes/por-email?email=%20%20")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());
    }

    @Test
    @DisplayName("AC-5: Deve retornar 400 ProblemDetail para e-mail em formato inválido ou acima de 160 caracteres")
    void deveRetornar400ProblemDetailParaEmailFormatoInvalidoOuAcimaDoLimite() throws Exception {
        mvc.perform(get("/api/v1/clientes/por-email").param("email", "invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());

        mvc.perform(get("/api/v1/clientes/por-email").param("email", "sem-dominio@"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());

        String email160 = "a".repeat(50) + "@" + "b".repeat(50) + "." + "c".repeat(54) + ".com";
        assertThat(email160).hasSize(160);
        salvarAtivo("Cliente Limite", email160);

        mvc.perform(get("/api/v1/clientes/por-email").param("email", "  " + email160 + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email160));

        String email161 = "a" + email160;
        assertThat(email161).hasSize(161);
        mvc.perform(get("/api/v1/clientes/por-email").param("email", email161))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());
    }

    @Test
    @DisplayName("AC-6: Deve retornar resumo consolidado {" + "total: 5, ativos: 3, inativos: 2} com soma consistente")
    void deveRetornarResumoConsolidadoComCincoClientesTresAtivosEDoisInativos() throws Exception {
        salvarAtivo("Ativo 1", "ativo1@empresa.com");
        salvarAtivo("Ativo 2", "ativo2@empresa.com");
        salvarAtivo("Ativo 3", "ativo3@empresa.com");
        salvarInativo("Inativo 1", "inativo1@empresa.com");
        salvarInativo("Inativo 2", "inativo2@empresa.com");

        mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(3)))
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.ativos").value(3))
                .andExpect(jsonPath("$.inativos").value(2));
    }

    @Test
    @DisplayName("AC-7: Deve retornar resumo consolidado com zeros quando não houver clientes cadastrados")
    void deveRetornarResumoComZerosQuandoBaseVazia() throws Exception {
        mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(3)))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.ativos").value(0))
                .andExpect(jsonPath("$.inativos").value(0));
    }

    @Test
    @DisplayName("AC-8 e Não-Regressão: Chamadas repetidas são idempotentes e não afetam /contagem, /email-existe, /clientes e /clientes/{id}")
    void deveGarantirIdempotenciaENaoRegressaoDosEndpointsExistentes() throws Exception {
        Cliente maria = salvarAtivo("Maria Silva", "maria@empresa.com");
        Cliente inativo = salvarInativo("Carlos Souza", "carlos@empresa.com");

        String busca1 = mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String busca2 = mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(busca1).isEqualTo(busca2);

        String resumo1 = mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.ativos").value(1))
                .andExpect(jsonPath("$.inativos").value(1))
                .andReturn().getResponse().getContentAsString();
        String resumo2 = mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(resumo1).isEqualTo(resumo2);

        assertThat(repository.findById(maria.getId()).orElseThrow().isAtivo()).isTrue();
        assertThat(repository.findById(inativo.getId()).orElseThrow().isAtivo()).isFalse();

        mvc.perform(get("/api/v1/clientes/contagem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/v1/clientes/contagem").param("ativo", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/v1/clientes/email-existe").param("email", " MARIA@EMPRESA.COM "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(true));
        mvc.perform(get("/api/v1/clientes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/v1/clientes/{id}", maria.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(maria.getId()))
                .andExpect(jsonPath("$.email").value("maria@empresa.com"));
    }
}
