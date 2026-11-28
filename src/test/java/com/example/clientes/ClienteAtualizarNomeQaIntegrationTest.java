package com.example.clientes;

import com.example.clientes.domain.Cliente;
import com.example.clientes.repository.ClienteRepository;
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
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ClienteAtualizarNomeQaIntegrationTest {

    private static final String ENDPOINT_NOME = "/api/v1/clientes/{id}/nome";
    private static final String ENDPOINT_EMAIL = "/api/v1/clientes/{id}/email";
    private static final String ENDPOINT_CLIENTE = "/api/v1/clientes/{id}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ClienteRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("QA SC-6: Deve preservar múltiplos espaços internos e remover espaços, tabs e quebras nas extremidades")
    void devePreservarMultiplosEspacosInternosERemoverWhitespaceDasExtremidades() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com");
        Instant criadoEmOriginal = ana.getCriadoEm();

        mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"  Maria   Silva  \"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Maria   Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        assertEquals("Maria   Silva", repository.findById(ana.getId()).orElseThrow().getNome());

        mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \" \\tMaria   Alberto\\n \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria   Alberto"));

        assertEquals("Maria   Alberto", repository.findById(ana.getId()).orElseThrow().getNome());

        MvcResult brancoResult = validarProblemDetail400(
                mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \" \\t\\n \"}")));

        assertSemVazamento(brancoResult, "Maria   Alberto", "ana.souza@exemplo.com");
        assertEquals("Maria   Alberto", repository.findById(ana.getId()).orElseThrow().getNome());
    }

    @Test
    @DisplayName("QA SC-15: Deve retornar 400 ProblemDetail para corpo ausente e 4xx sem vazamento para Content-Type inválido")
    void deveRejeitarCorpoAusenteEContentTypeInvalido() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com");

        MvcResult semCorpo = validarProblemDetail400(
                mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)));

        assertSemVazamento(semCorpo, "Ana Souza", "ana.souza@exemplo.com");

        MvcResult contentTypeInvalido = mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("{\"nome\": \"Maria Silva\"}"))
                .andExpect(status().is4xxClientError())
                .andReturn();

        assertSemVazamento(contentTypeInvalido, "Ana Souza", "ana.souza@exemplo.com", "Maria Silva");
        assertEquals("Ana Souza", repository.findById(ana.getId()).orElseThrow().getNome());
    }

    @Test
    @DisplayName("QA SC-19: Deve processar múltiplas requisições consecutivas sem autenticação nem bloqueio de taxa")
    void deveProcessarMultiplasRequisicoesConsecutivasSemAutenticacao() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com");
        List<String> nomes = List.of(
                "Maria Um",
                "Maria Dois",
                "Maria Tres",
                "Maria Quatro",
                "Maria Cinco"
        );

        for (String nome : nomes) {
            mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\": \"" + nome + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nome").value(nome))
                    .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                    .andExpect(jsonPath("$.ativo").value(true));
        }

        assertEquals("Maria Cinco", repository.findById(ana.getId()).orElseThrow().getNome());
    }

    @Test
    @DisplayName("QA SC-20: Deve manter retrocompatibilidade com PATCH /email e PUT /api/v1/clientes/{id}")
    void deveManterRetrocompatibilidadeComPatchEmailEPutAtualizar() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com");
        Instant criadoEmOriginal = ana.getCriadoEm();

        mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Maria Silva\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"));

        mvc.perform(patch(ENDPOINT_EMAIL, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"maria.silva@exemplo.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria.silva@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        mvc.perform(put(ENDPOINT_CLIENTE, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Maria Atualizada\", \"email\": \"maria.atualizada@exemplo.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Atualizada"))
                .andExpect(jsonPath("$.email").value("maria.atualizada@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        mvc.perform(get(ENDPOINT_CLIENTE, ana.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria Atualizada"))
                .andExpect(jsonPath("$.email").value("maria.atualizada@exemplo.com"));
    }

    @Test
    @DisplayName("QA SC-22: Deve rejeitar tentativa de SQL injection e IDs negativos ou zero em ProblemDetail sem vazamento")
    void deveRejeitarSqlInjectionEIdsNaoPositivosSemVazamento() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com");

        MvcResult sqlInjection = validarProblemDetail400(
                mvc.perform(patch(ENDPOINT_NOME, "1 OR 1=1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Maria Silva\"}")));

        assertSemVazamento(sqlInjection, "Ana Souza", "ana.souza@exemplo.com", "Maria Silva");

        for (long idInexistente : List.of(-1L, 0L)) {
            MvcResult naoEncontrado = mvc.perform(patch(ENDPOINT_NOME, idInexistente)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\": \"Maria Silva\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.title").value("Not Found"))
                    .andExpect(jsonPath("$.detail").value("Cliente " + idInexistente + " não encontrado"))
                    .andReturn();

            assertSemVazamento(naoEncontrado, "Ana Souza", "ana.souza@exemplo.com", "Maria Silva");
        }

        assertEquals(1L, repository.count());
        assertEquals("Ana Souza", repository.findById(ana.getId()).orElseThrow().getNome());
    }

    @Test
    @DisplayName("QA SC-23: Deve tratar acentuação, apóstrofo e wildcards (% e _) como texto literal sem afetar outros clientes")
    void deveTratarAcentuacaoApostrofoEWildcardsLiteralmente() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com");
        Cliente carlos = salvarERecarregar("Carlos Lima", "carlos@exemplo.com");
        Instant criadoEmAna = ana.getCriadoEm();
        Instant criadoEmCarlos = carlos.getCriadoEm();
        String nomeEspecial = "João D'Ávila %_ Teste";

        mvc.perform(patch(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"" + nomeEspecial + "\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value(nomeEspecial))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmAna.toString()));

        Cliente anaPersistida = repository.findById(ana.getId()).orElseThrow();
        Cliente carlosPersistido = repository.findById(carlos.getId()).orElseThrow();
        assertEquals(nomeEspecial, anaPersistida.getNome());
        assertEquals("ana.souza@exemplo.com", anaPersistida.getEmail());
        assertEquals("Carlos Lima", carlosPersistido.getNome());
        assertEquals("carlos@exemplo.com", carlosPersistido.getEmail());
        assertEquals(criadoEmCarlos, carlosPersistido.getCriadoEm());
    }

    private Cliente salvarERecarregar(String nome, String email) {
        Cliente salvo = repository.save(new Cliente(nome, email));
        return repository.findById(salvo.getId()).orElseThrow();
    }

    private MvcResult validarProblemDetail400(ResultActions actions) throws Exception {
        return actions
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andReturn();
    }

    private void assertSemVazamento(MvcResult result, String... termosProibidos) {
        String corpo = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        String corpoLower = corpo.toLowerCase(Locale.ROOT);

        for (String termo : termosProibidos) {
            assertFalse(corpoLower.contains(termo.toLowerCase(Locale.ROOT)),
                    "Resposta expôs informação sensível: " + termo);
        }

        for (String interno : List.of("com.example.", "stacktrace", "hibernate", "jdbc", "select ", "update ")) {
            assertFalse(corpoLower.contains(interno),
                    "Resposta expôs detalhe interno: " + interno);
        }
    }
}
