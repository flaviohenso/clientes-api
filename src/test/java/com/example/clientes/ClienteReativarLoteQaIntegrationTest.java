package com.example.clientes;

import com.example.clientes.domain.Cliente;
import com.example.clientes.repository.ClienteRepository;
import com.example.clientes.service.ClienteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ClienteReativarLoteQaIntegrationTest {

    private static final String ENDPOINT_REATIVAR_LOTE = "/api/v1/clientes/reativar-lote";
    private static final String ENDPOINT_INATIVAR_LOTE = "/api/v1/clientes/inativar-lote";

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

    private static String payloadLote(List<Long> ids) {
        String itens = ids.stream()
                .map(id -> id == null ? "null" : id.toString())
                .collect(Collectors.joining(", "));
        return "{\"ids\":[%s]}".formatted(itens);
    }

    private ResultActions executarPatch(String endpoint, String payloadJson) throws Exception {
        return mvc.perform(patch(endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadJson));
    }

    private long calcularIdInexistente(Cliente... clientes) {
        long maxId = 0L;
        for (Cliente cliente : clientes) {
            if (cliente.getId() > maxId) {
                maxId = cliente.getId();
            }
        }
        long idInexistente = Math.max(999L, maxId + 100L);
        assertFalse(repository.existsById(idInexistente));
        return idInexistente;
    }

    private static void assertSemVazamentoInterno(
            String body,
            String nomePii,
            String emailPii,
            boolean verificarPacotesJava) {
        if (nomePii != null) {
            assertFalse(body.contains(nomePii));
        }
        if (emailPii != null) {
            assertFalse(body.contains(emailPii));
        }
        if (verificarPacotesJava) {
            assertFalse(body.contains("java.lang."));
            assertFalse(body.contains("org.springframework."));
            assertFalse(body.contains("com.example.clientes"));
        }
        assertFalse(body.contains("at com.example"));
        assertFalse(body.contains("at org.springframework"));
        assertFalse(body.contains("at java."));
        assertFalse(body.contains("SQLException"));
        assertFalse(body.contains("JdbcSQL"));
        assertFalse(body.contains("Hibernate"));
    }

    private static void assertContentTypeJsonOuProblemJson(MvcResult result) {
        String contentType = result.getResponse().getContentType();
        assertNotNull(contentType);
        assertTrue(contentType.contains("application/problem+json") || contentType.contains("application/json"));
    }

    @Test
    @DisplayName("Deve reativar lote com exatamente 1 ID válido (SC-4)")
    void deveReativarLoteComExatamenteUmId() throws Exception {
        Cliente c1 = salvarInativo("Unico Cliente", "qa.unico@exemplo.com");
        Cliente fora = salvarInativo("Fora Lote", "qa.unico.fora@exemplo.com");

        executarPatch(ENDPOINT_REATIVAR_LOTE, payloadLote(List.of(c1.getId())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(2)))
                .andExpect(jsonPath("$.totalProcessados").value(1))
                .andExpect(jsonPath("$.idsReativados", hasSize(1)))
                .andExpect(jsonPath("$.idsReativados[0]").value(c1.getId()));

        assertTrue(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(fora.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve aceitar lote de 100 itens compostos por duplicatas e desduplicar preservando ordem (SC-6)")
    void deveAceitarLoteDe100ItensComDuplicatasEDesduplicarNaOrdem() throws Exception {
        Cliente c1 = salvarInativo("Cliente Um", "qa.dup100.1@exemplo.com");
        Cliente c2 = salvarInativo("Cliente Dois", "qa.dup100.2@exemplo.com");
        Cliente fora = salvarInativo("Cliente Fora", "qa.dup100.fora@exemplo.com");

        List<Long> ids = new ArrayList<>(100);
        for (int i = 0; i < 60; i++) {
            ids.add(c2.getId());
        }
        for (int i = 0; i < 40; i++) {
            ids.add(c1.getId());
        }

        executarPatch(ENDPOINT_REATIVAR_LOTE, payloadLote(ids))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(2))
                .andExpect(jsonPath("$.idsReativados", hasSize(2)))
                .andExpect(jsonPath("$.idsReativados[0]").value(c2.getId()))
                .andExpect(jsonPath("$.idsReativados[1]").value(c1.getId()));

        assertTrue(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(fora.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve preservar ordem não crescente e contrato exato da resposta 200 OK (SC-17)")
    void devePreservarOrdemNaoCrescenteEContratoExatoNaResposta200() throws Exception {
        Cliente c1 = salvarInativo("Primeiro ID", "qa.ordem1@exemplo.com");
        Cliente c2 = salvarAtivo("Segundo ID", "qa.ordem2@exemplo.com");
        Cliente c3 = salvarInativo("Terceiro ID", "qa.ordem3@exemplo.com");

        executarPatch(ENDPOINT_REATIVAR_LOTE, payloadLote(List.of(c3.getId(), c1.getId(), c2.getId())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(2)))
                .andExpect(jsonPath("$.totalProcessados").value(3))
                .andExpect(jsonPath("$.idsReativados", hasSize(3)))
                .andExpect(jsonPath("$.idsReativados[0]").value(c3.getId()))
                .andExpect(jsonPath("$.idsReativados[1]").value(c1.getId()))
                .andExpect(jsonPath("$.idsReativados[2]").value(c2.getId()));
    }

    @Test
    @DisplayName("Deve realizar rollback atômico quando ID inexistente estiver no início ou no fim do lote (SC-9, SC-10)")
    void deveRealizarRollbackAtomicoQuandoIdInexistenteEstiverNoInicioOuFimDoLote() throws Exception {
        Cliente c1 = salvarInativo("Inativo", "qa.pos1@exemplo.com");
        Cliente c2 = salvarAtivo("Ativo", "qa.pos2@exemplo.com");
        long idInexistente = calcularIdInexistente(c1, c2);

        executarPatch(ENDPOINT_REATIVAR_LOTE, payloadLote(List.of(c1.getId(), c2.getId(), idInexistente)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").value("Cliente %d não encontrado".formatted(idInexistente)));

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());

        executarPatch(ENDPOINT_REATIVAR_LOTE, payloadLote(List.of(idInexistente, c1.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").value("Cliente %d não encontrado".formatted(idInexistente)));

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve retornar 400 sem alterar base quando lista ids contiver apenas elemento nulo (SC-15)")
    void deveRetornar400SemAlterarBaseQuandoListaIdsContiverApenasElementoNulo() throws Exception {
        Cliente c1 = salvarInativo("Inativo", "qa.sonulo@exemplo.com");

        executarPatch(ENDPOINT_REATIVAR_LOTE, "{\"ids\":[null]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve retornar 400 para tipo inválido na lista e JSON malformado sem alterar base (SC-16)")
    void deveRetornar400ParaTipoInvalidoEJsonMalformadoSemAlterarBase() throws Exception {
        Cliente c1 = salvarInativo("Inativo", "qa.malformado@exemplo.com");

        MvcResult resultTipo = executarPatch(ENDPOINT_REATIVAR_LOTE, "{\"ids\":[\"abc\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andReturn();
        assertSemVazamentoInterno(
                resultTipo.getResponse().getContentAsString(StandardCharsets.UTF_8),
                c1.getNome(),
                c1.getEmail(),
                false);

        MvcResult resultMalformado = executarPatch(ENDPOINT_REATIVAR_LOTE, "{\"ids\":[1,")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andReturn();
        assertSemVazamentoInterno(
                resultMalformado.getResponse().getContentAsString(StandardCharsets.UTF_8),
                c1.getNome(),
                c1.getEmail(),
                false);

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve retornar ProblemDetail sem vazar PII ou detalhes internos em erros 404 e 400 (SC-18, SC-20)")
    void deveRetornarProblemDetailSemVazarPiiOuDetalhesInternosEmErros404E400() throws Exception {
        Cliente c1 = salvarInativo("Maria Sigilosa", "maria.sigilosa.pii@exemplo.com");
        long idInexistente = calcularIdInexistente(c1);

        MvcResult result404 = executarPatch(
                ENDPOINT_REATIVAR_LOTE,
                payloadLote(List.of(c1.getId(), idInexistente)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andReturn();
        assertContentTypeJsonOuProblemJson(result404);
        assertSemVazamentoInterno(
                result404.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "Maria Sigilosa",
                "maria.sigilosa.pii@exemplo.com",
                true);

        MvcResult result400 = executarPatch(
                ENDPOINT_REATIVAR_LOTE,
                "{\"ids\":[%d, null]}".formatted(c1.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andReturn();
        assertContentTypeJsonOuProblemJson(result400);
        assertSemVazamentoInterno(
                result400.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "Maria Sigilosa",
                "maria.sigilosa.pii@exemplo.com",
                true);

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve rejeitar tentativa de SQL injection e wildcards no array ids sem alterar registros (SC-21)")
    void deveRejeitarSqlInjectionEWildcardsSemAlterarRegistros() throws Exception {
        Cliente c1 = salvarInativo("Cliente Um", "qa.sqli1@exemplo.com");
        Cliente c2 = salvarInativo("Cliente Dois", "qa.sqli2@exemplo.com");

        MvcResult result = executarPatch(
                ENDPOINT_REATIVAR_LOTE,
                "{\"ids\":[\"1 OR 1=1\", \"%_\", \"1; DROP TABLE clientes;--\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andReturn();

        assertSemVazamentoInterno(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8),
                null,
                null,
                false);
        assertEquals(2L, repository.count());
        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c2.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve retornar 404 ProblemDetail para IDs não positivos em paridade com inativar-lote")
    void deveRetornar404ParaIdsNaoPositivosEmParidadeComInativarLote() throws Exception {
        Cliente c1 = salvarInativo("Cliente Inativo", "qa.naopos1@exemplo.com");
        Cliente c2 = salvarAtivo("Cliente Ativo", "qa.naopos2@exemplo.com");

        executarPatch(ENDPOINT_REATIVAR_LOTE, payloadLote(List.of(c1.getId(), 0L, -1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Cliente 0 não encontrado"));
        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());

        executarPatch(ENDPOINT_INATIVAR_LOTE, payloadLote(List.of(c2.getId(), 0L, -1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Cliente 0 não encontrado"));
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
    }
}
