package com.example.clientes;

import com.example.clientes.domain.Cliente;
import com.example.clientes.dto.ClienteInativacaoLoteRequest;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ClientePorEmailEResumoQaIntegrationTest {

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
    @DisplayName("SC-1 e Edge Case: Busca por e-mail exato minúsculo e subendereço (+tag) com espaços múltiplos")
    void deveBuscarClienteAtivoPorEmailExatoMinisculoESubendereco() throws Exception {
        Cliente maria = salvarAtivo("Maria Silva", "maria@empresa.com");
        Cliente vip = salvarAtivo("Maria VIP", "maria.silva+tag@empresa.com");

        mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(maria.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(true));

        mvc.perform(get(URI.create("/api/v1/clientes/por-email?email=%20%20Maria.Silva%2Btag@Empresa.COM%20")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(vip.getId()))
                .andExpect(jsonPath("$.email").value("maria.silva+tag@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    @DisplayName("SC-7 e SC-8: Rejeita variações sintáticas inválidas e e-mail com 260 caracteres em ProblemDetail 400")
    void deveRejeitarEmailCom260CaracteresEVariaoesInvalidasRetornando400ProblemDetail() throws Exception {
        for (String invalido : List.of("@empresa.com", "maria silva@empresa.com", "empresa.com", "maria@")) {
            mvc.perform(get("/api/v1/clientes/por-email").param("email", invalido))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").isNotEmpty());
        }

        String email260 = "a".repeat(60) + "@" + "b".repeat(60) + "." + "c".repeat(60) + "." + "d".repeat(73) + ".com";
        assertThat(email260).hasSize(260);

        mvc.perform(get("/api/v1/clientes/por-email").param("email", email260))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());
    }

    @Test
    @DisplayName("SC-11 e Edge Case: Resumo reflete transições de inativação/reativação e ignora query params extras")
    void deveRefletirTransicoesDeInativacaoEReativacaoNoResumoMantendoInvariante() throws Exception {
        Cliente c1 = salvarAtivo("Cliente 1", "c1@empresa.com");
        Cliente c2 = salvarAtivo("Cliente 2", "c2@empresa.com");
        Cliente c3 = salvarAtivo("Cliente 3", "c3@empresa.com");
        Cliente c4 = salvarAtivo("Cliente 4", "c4@empresa.com");

        mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.ativos").value(4))
                .andExpect(jsonPath("$.inativos").value(0));

        service.inativarEmLote(new ClienteInativacaoLoteRequest(List.of(c1.getId(), c2.getId(), c3.getId(), c4.getId())));

        mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.ativos").value(0))
                .andExpect(jsonPath("$.inativos").value(4));

        service.reativar(c1.getId());

        mvc.perform(get("/api/v1/clientes/resumo").param("ativo", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.ativos").value(1))
                .andExpect(jsonPath("$.inativos").value(3));
    }

    @Test
    @DisplayName("SC-12 e SC-13: Três chamadas consecutivas são idempotentes e payload de /por-email iguala GET /{id}")
    void deveManterIdempotenciaEmTresChamadasConsecutivasECompararEstruturaComBuscarPorId() throws Exception {
        Cliente maria = salvarAtivo("Maria Silva", "maria@empresa.com");
        salvarAtivo("Ana Costa", "ana@empresa.com");
        salvarAtivo("Pedro Alves", "pedro@empresa.com");
        salvarInativo("Inativo 1", "inativo1@empresa.com");
        salvarInativo("Inativo 2", "inativo2@empresa.com");

        String porId = mvc.perform(get("/api/v1/clientes/{id}", maria.getId()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String emailCall1 = mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String emailCall2 = mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String emailCall3 = mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(emailCall1).isEqualTo(porId).isEqualTo(emailCall2).isEqualTo(emailCall3);

        String resumoCall1 = mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String resumoCall2 = mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String resumoCall3 = mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(resumoCall1).isEqualTo(resumoCall2).isEqualTo(resumoCall3);
        assertThat(repository.count()).isEqualTo(5);
    }

    @Test
    @DisplayName("SC-14: Protege contra busca parcial, wildcards SQL (% e _) e SQL injection sem vazar PII")
    void deveProtegerContraWildcardsSqlSubstringsEInjecaoSemVazarPii(CapturedOutput output) throws Exception {
        salvarAtivo("Maria Underline", "maria_silva@empresa.com");

        String emailWildcardPercent = "%@empresa.com";
        MvcResult resPercent = mvc.perform(get(URI.create("/api/v1/clientes/por-email?email=%25@empresa.com")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andReturn();
        assertThat(resPercent.getResponse().getContentAsString()).doesNotContain(emailWildcardPercent);
        assertThat(resPercent.getResponse().getContentAsString()).doesNotContain("maria_silva@empresa.com");

        String emailWildcardUnderscore = "m_ria_silva@empresa.com";
        MvcResult resUnderscore = mvc.perform(get("/api/v1/clientes/por-email").param("email", emailWildcardUnderscore))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andReturn();
        assertThat(resUnderscore.getResponse().getContentAsString()).doesNotContain(emailWildcardUnderscore);
        assertThat(resUnderscore.getResponse().getContentAsString()).doesNotContain("maria_silva@empresa.com");

        String payloadSqlInjection = "' OR 1=1--@empresa.com";
        MvcResult resSql = mvc.perform(get("/api/v1/clientes/por-email").param("email", payloadSqlInjection))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andReturn();
        assertThat(resSql.getResponse().getContentAsString()).doesNotContain("maria_silva@empresa.com");
        assertThat(output.getAll()).doesNotContain(emailWildcardPercent);
        assertThat(output.getAll()).doesNotContain(emailWildcardUnderscore);
    }
}
