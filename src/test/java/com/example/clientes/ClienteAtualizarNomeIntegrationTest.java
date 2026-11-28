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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ClienteAtualizarNomeIntegrationTest {

    private static final String ENDPOINT_NOME = "/api/v1/clientes/{id}/nome";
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
    @DisplayName("Deve atualizar nome de cliente ativo no banco e preservar email, ativo e criadoEm (AC-1)")
    void deveAtualizarNomeDeClienteAtivoEPreservarDemaisCampos() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();

        executarPatchNome(ana.getId(), payloadNome("Maria Silva"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        assertClienteNoBanco(ana.getId(), "Maria Silva", "ana.souza@exemplo.com", true, criadoEmOriginal);

        mvc.perform(get(ENDPOINT_CLIENTE, ana.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));
    }

    @Test
    @DisplayName("Deve persistir nome com remoção de espaços nas extremidades preservando espaços internos (AC-2)")
    void deveRemoverEspacosDasExtremidadesEPreservarInternos() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();

        executarPatchNome(ana.getId(), payloadNome("  Maria da Silva  "))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Maria da Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        assertClienteNoBanco(ana.getId(), "Maria da Silva", "ana.souza@exemplo.com", true, criadoEmOriginal);
    }

    @Test
    @DisplayName("Deve atualizar nome (inclusive com trim) de cliente inativo preservando ativo=false, email e criadoEm (AC-3)")
    void deveAtualizarNomeDeClienteInativoSemReativar() throws Exception {
        Cliente carlos = salvarERecarregar("Carlos Lima", "carlos@exemplo.com", false);
        Instant criadoEmOriginal = carlos.getCriadoEm();
        assertFalse(carlos.isAtivo());

        executarPatchNome(carlos.getId(), payloadNome("Carlos Alberto Lima"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(carlos.getId()))
                .andExpect(jsonPath("$.nome").value("Carlos Alberto Lima"))
                .andExpect(jsonPath("$.email").value("carlos@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        assertClienteNoBanco(carlos.getId(), "Carlos Alberto Lima", "carlos@exemplo.com", false, criadoEmOriginal);

        executarPatchNome(carlos.getId(), payloadNome("  Carlos Alberto Junior  "))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(carlos.getId()))
                .andExpect(jsonPath("$.nome").value("Carlos Alberto Junior"))
                .andExpect(jsonPath("$.email").value("carlos@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        assertClienteNoBanco(carlos.getId(), "Carlos Alberto Junior", "carlos@exemplo.com", false, criadoEmOriginal);
    }

    @Test
    @DisplayName("Deve tratar atualização idempotente com mesmo nome exato e com espaços nas extremidades (AC-4)")
    void deveTratarAtualizacaoIdempotenteComMesmoNome() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com", true);
        Instant criadoEmOriginal = maria.getCriadoEm();

        for (String nomeEnviado : List.of("Maria Silva", "  Maria Silva  ")) {
            executarPatchNome(maria.getId(), payloadNome(nomeEnviado))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value(maria.getId()))
                    .andExpect(jsonPath("$.nome").value("Maria Silva"))
                    .andExpect(jsonPath("$.email").value("maria@exemplo.com"))
                    .andExpect(jsonPath("$.ativo").value(true))
                    .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

            assertClienteNoBanco(maria.getId(), "Maria Silva", "maria@exemplo.com", true, criadoEmOriginal);
        }
    }

    @Test
    @DisplayName("Deve permitir nomes iguais em clientes distintos preservando os dados de ambos")
    void devePermitirNomesIguaisEmClientesDistintos() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria1@exemplo.com", true);
        Cliente ana = salvarERecarregar("Ana Souza", "ana@exemplo.com", true);
        Instant criadoEmMaria = maria.getCriadoEm();
        Instant criadoEmAna = ana.getCriadoEm();

        executarPatchNome(ana.getId(), payloadNome("Maria Silva"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmAna.toString()));

        assertClienteNoBanco(maria.getId(), "Maria Silva", "maria1@exemplo.com", true, criadoEmMaria);
        assertClienteNoBanco(ana.getId(), "Maria Silva", "ana@exemplo.com", true, criadoEmAna);
    }

    @Test
    @DisplayName("Deve aceitar limites exatos de 2 e 120 caracteres úteis inclusive com trim (AC-5)")
    void deveAceitarLimitesExatosDe2E120CaracteresUteis() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();
        String nome120A = "A".repeat(120);
        String nome120B = "B".repeat(120);

        List<String[]> cenariosLimites = List.of(
                new String[]{"Li", "Li"},
                new String[]{"  Jo  ", "Jo"},
                new String[]{nome120A, nome120A},
                new String[]{"  " + nome120B + "  ", nome120B}
        );

        for (String[] cenario : cenariosLimites) {
            String entrada = cenario[0];
            String esperado = cenario[1];

            executarPatchNome(ana.getId(), payloadNome(entrada))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value(ana.getId()))
                    .andExpect(jsonPath("$.nome").value(esperado))
                    .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                    .andExpect(jsonPath("$.ativo").value(true))
                    .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

            assertClienteNoBanco(ana.getId(), esperado, "ana.souza@exemplo.com", true, criadoEmOriginal);
        }
    }

    @Test
    @DisplayName("Deve retornar 404 ProblemDetail sem vazamento de PII quando cliente não existir (AC-6)")
    void deveRetornar404ProblemDetailSemVazamentoDePii() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();
        long idInexistente = ana.getId() + 9999L;
        String nomeEnviado = "Maria Silva Confidencial";

        MvcResult result = validarProblemDetail(
                executarPatchNome(idInexistente, payloadNome(nomeEnviado)), 404, "Not Found")
                .andExpect(jsonPath("$.detail").value("Cliente " + idInexistente + " não encontrado"))
                .andReturn();

        assertSemVazamentoPiiEInterno(result, nomeEnviado, "Ana Souza", "ana.souza@exemplo.com");
        assertEquals(1L, repository.count());
        assertClienteNoBanco(ana.getId(), "Ana Souza", "ana.souza@exemplo.com", true, criadoEmOriginal);
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail para nome ausente, nulo, vazio ou apenas espaços sem vazamento de PII (AC-7)")
    void deveRetornar400ProblemDetailParaPayloadsAusentesOuEmBranco() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();

        List<String> payloadsInvalidos = List.of(
                "{}",
                "{\"nome\": null}",
                payloadNome(""),
                payloadNome("   ")
        );

        for (String payload : payloadsInvalidos) {
            MvcResult result = validarProblemDetail(
                    executarPatchNome(ana.getId(), payload), 400, "Bad Request")
                    .andReturn();

            assertSemVazamentoPiiEInterno(result, "Ana Souza", "ana.souza@exemplo.com");
            assertClienteNoBanco(ana.getId(), "Ana Souza", "ana.souza@exemplo.com", true, criadoEmOriginal);
        }
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail para nome menor que 2 ou maior que 120 caracteres úteis sem vazamento de PII (AC-8)")
    void deveRetornar400ProblemDetailParaTamanhosForaDoLimite() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();
        String nomeLongoComPii = "NomeConfidencialPii" + "X".repeat(102);
        assertEquals(121, nomeLongoComPii.length());

        List<String> entradasInvalidas = List.of("A", "  A  ", nomeLongoComPii);

        for (String entrada : entradasInvalidas) {
            MvcResult result = validarProblemDetail(
                    executarPatchNome(ana.getId(), payloadNome(entrada)), 400, "Bad Request")
                    .andReturn();

            assertSemVazamentoPiiEInterno(result, "Ana Souza", "ana.souza@exemplo.com", "NomeConfidencialPii");
            assertClienteNoBanco(ana.getId(), "Ana Souza", "ana.souza@exemplo.com", true, criadoEmOriginal);
        }
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail para JSON malformado, tipo inválido e ID inválido na URL")
    void deveRetornar400ProblemDetailParaRequisicoesMalformadas() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();

        MvcResult jsonMalformado = validarProblemDetail(
                executarPatchNome(ana.getId(), "{\"nome\": \"Maria\""), 400, "Bad Request")
                .andReturn();
        assertSemVazamentoPiiEInterno(jsonMalformado, "Ana Souza", "ana.souza@exemplo.com");

        MvcResult tipoInvalido = validarProblemDetail(
                executarPatchNome(ana.getId(), "{\"nome\": [\"Maria\"]}"), 400, "Bad Request")
                .andReturn();
        assertSemVazamentoPiiEInterno(tipoInvalido, "Ana Souza", "ana.souza@exemplo.com");

        MvcResult idInvalido = validarProblemDetail(
                mvc.perform(patch(ENDPOINT_NOME, "abc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadNome("Maria Silva"))),
                400,
                "Bad Request")
                .andReturn();
        assertSemVazamentoPiiEInterno(idInvalido, "Ana Souza", "ana.souza@exemplo.com", "Maria Silva");

        assertClienteNoBanco(ana.getId(), "Ana Souza", "ana.souza@exemplo.com", true, criadoEmOriginal);
    }

    @Test
    @DisplayName("Deve impedir sobrescrita de email e ativo quando payload contiver campos extras")
    void deveImpedirSobrescritaDeCamposExtrasNoJson() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);

        MvcResult result = executarPatchNome(
                ana.getId(),
                "{\"nome\": \"Maria Campos Extras\", \"email\": \"invasor@exemplo.com\", \"ativo\": false}")
                .andReturn();

        int status = result.getResponse().getStatus();
        assertTrue(status == 200 || status == 400);

        Cliente persistido = repository.findById(ana.getId()).orElseThrow();
        assertEquals("ana.souza@exemplo.com", persistido.getEmail());
        assertTrue(persistido.isAtivo());
    }

    @Test
    @DisplayName("Deve retornar 405 para métodos HTTP não suportados na rota /nome preservando cliente")
    void deveRetornar405ParaMetodosNaoSuportadosNaRotaDeNome() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();
        String body = payloadNome("Maria Silva");

        mvc.perform(get(ENDPOINT_NOME, ana.getId()))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(post(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(put(ENDPOINT_NOME, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(delete(ENDPOINT_NOME, ana.getId()))
                .andExpect(status().isMethodNotAllowed());

        assertClienteNoBanco(ana.getId(), "Ana Souza", "ana.souza@exemplo.com", true, criadoEmOriginal);
    }

    @Test
    @DisplayName("Deve operar sem autenticação adicional e preservar integralmente PUT /api/v1/clientes/{id} (AC-9)")
    void deveOperarSemAutenticacaoEPreservarContratoDePutAtualizar() throws Exception {
        Cliente ana = salvarERecarregar("Ana Souza", "ana.souza@exemplo.com", true);
        Instant criadoEmOriginal = ana.getCriadoEm();

        executarPatchNome(ana.getId(), payloadNome("Maria Silva"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"));

        mvc.perform(put(ENDPOINT_CLIENTE, ana.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Ana Atualizada\", \"email\": \"ana.nova@exemplo.com\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(ana.getId()))
                .andExpect(jsonPath("$.nome").value("Ana Atualizada"))
                .andExpect(jsonPath("$.email").value("ana.nova@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        assertClienteNoBanco(ana.getId(), "Ana Atualizada", "ana.nova@exemplo.com", true, criadoEmOriginal);
    }

    private Cliente salvarERecarregar(String nome, String email, boolean ativo) {
        Cliente cliente = new Cliente(nome, email);
        if (!ativo) {
            cliente.inativar();
        }
        Cliente salvo = repository.saveAndFlush(cliente);
        return repository.findById(salvo.getId()).orElseThrow();
    }

    private ResultActions executarPatchNome(Long id, String payload) throws Exception {
        return mvc.perform(patch(ENDPOINT_NOME, id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload));
    }

    private ResultActions validarProblemDetail(ResultActions actions, int expectedStatus, String expectedTitle)
            throws Exception {
        return actions
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.title").value(expectedTitle))
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    private void assertClienteNoBanco(Long id,
                                      String nomeEsperado,
                                      String emailEsperado,
                                      boolean ativoEsperado,
                                      Instant criadoEmEsperado) {
        Cliente persistido = repository.findById(id).orElseThrow();
        assertEquals(nomeEsperado, persistido.getNome());
        assertEquals(emailEsperado, persistido.getEmail());
        assertEquals(ativoEsperado, persistido.isAtivo());
        assertEquals(criadoEmEsperado, persistido.getCriadoEm());
    }

    private static void assertSemVazamentoPiiEInterno(MvcResult result, String... termosProibidos) {
        String body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        String bodyLower = body.toLowerCase(Locale.ROOT);

        assertFalse(bodyLower.contains("exception"), "Resposta não deve vazar nomes de exceção");
        assertFalse(bodyLower.contains("java.lang"), "Resposta não deve vazar stack trace Java");
        assertFalse(bodyLower.contains("org.springframework"), "Resposta não deve vazar pacotes internos do Spring");
        assertFalse(bodyLower.contains("com.example.clientes"), "Resposta não deve vazar pacotes da aplicação");
        assertFalse(bodyLower.contains("select "), "Resposta não deve vazar consultas SQL");
        assertFalse(bodyLower.contains("update "), "Resposta não deve vazar comandos SQL");

        for (String termo : termosProibidos) {
            if (termo != null && !termo.isEmpty()) {
                assertFalse(bodyLower.contains(termo.toLowerCase(Locale.ROOT)),
                        "Resposta não deve expor dado sensível/PII: " + termo);
            }
        }
    }

    private static String payloadNome(String nome) {
        String escaped = nome.replace("\\", "\\\\").replace("\"", "\\\"");
        return "{\"nome\": \"" + escaped + "\"}";
    }
}
