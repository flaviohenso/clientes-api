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
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ClienteReativarLoteIntegrationTest {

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

    private List<Cliente> salvarClientesAtivosEmLote(int quantidade, String prefixoEmail) {
        List<Cliente> novos = new ArrayList<>(quantidade);
        for (int i = 1; i <= quantidade; i++) {
            novos.add(new Cliente("Cliente Lote " + i, "%s.%d@exemplo.com".formatted(prefixoEmail, i)));
        }
        List<Cliente> salvos = new ArrayList<>(quantidade);
        repository.saveAll(novos).forEach(salvos::add);
        return salvos;
    }

    private static String payloadLote(List<Long> ids) {
        String itens = ids.stream()
                .map(id -> id == null ? "null" : id.toString())
                .collect(Collectors.joining(", "));
        return "{\"ids\":[%s]}".formatted(itens);
    }

    private ResultActions executarPatchLote(String endpoint, String payloadJson) throws Exception {
        return mvc.perform(patch(endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadJson));
    }

    private ResultActions executarPatchReativarLote(String payloadJson) throws Exception {
        return executarPatchLote(ENDPOINT_REATIVAR_LOTE, payloadJson);
    }

    private ResultActions executarPatchInativarLote(String payloadJson) throws Exception {
        return executarPatchLote(ENDPOINT_INATIVAR_LOTE, payloadJson);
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

    private void assertPatchReativarLoteInvalidoPreservaEstado(
            String payloadJson,
            List<Cliente> clientesParaVerificar) throws Exception {
        long ativosAntes = repository.countByAtivo(true);
        long inativosAntes = repository.countByAtivo(false);
        List<Boolean> estadosAntes = clientesParaVerificar.stream()
                .map(cliente -> repository.findById(cliente.getId()).orElseThrow().isAtivo())
                .toList();

        executarPatchReativarLote(payloadJson)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertEquals(ativosAntes, repository.countByAtivo(true));
        assertEquals(inativosAntes, repository.countByAtivo(false));
        for (int i = 0; i < clientesParaVerificar.size(); i++) {
            Cliente persistido = repository.findById(clientesParaVerificar.get(i).getId()).orElseThrow();
            assertEquals(estadosAntes.get(i), persistido.isAtivo());
        }
    }

    @Test
    @DisplayName("Deve reativar lote misto preservando dados cadastrais e clientes fora do lote (CLI-30 AC-1)")
    void deveReativarLoteMistoPreservandoDadosEClientesForaDoLote() throws Exception {
        Cliente c1 = salvarInativo("Cliente Um", "misto1@exemplo.com");
        Cliente c2 = salvarAtivo("Cliente Dois", "misto2@exemplo.com");
        Cliente c3 = salvarInativo("Cliente Tres", "misto3@exemplo.com");
        Cliente foraDoLoteInativo = salvarInativo("Fora Inativo", "fora.inativo@exemplo.com");
        Cliente foraDoLoteAtivo = salvarAtivo("Fora Ativo", "fora.ativo@exemplo.com");
        Instant c1CriadoEm = c1.getCriadoEm();

        executarPatchReativarLote(payloadLote(List.of(c1.getId(), c2.getId(), c3.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(3))
                .andExpect(jsonPath("$.idsReativados", hasSize(3)))
                .andExpect(jsonPath("$.idsReativados[0]").value(c1.getId()))
                .andExpect(jsonPath("$.idsReativados[1]").value(c2.getId()))
                .andExpect(jsonPath("$.idsReativados[2]").value(c3.getId()));

        Cliente c1Atualizado = repository.findById(c1.getId()).orElseThrow();
        assertTrue(c1Atualizado.isAtivo());
        assertEquals("Cliente Um", c1Atualizado.getNome());
        assertEquals("misto1@exemplo.com", c1Atualizado.getEmail());
        assertEquals(c1CriadoEm, c1Atualizado.getCriadoEm());

        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c3.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(foraDoLoteInativo.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(foraDoLoteAtivo.getId()).orElseThrow().isAtivo());

        mvc.perform(get("/api/v1/clientes/{id}", c1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(c1.getId()))
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    @DisplayName("Deve manter clientes já ativos de forma idempotente em chamadas repetidas (CLI-30 AC-2)")
    void deveManterClientesJaAtivosDeFormaIdempotenteEmChamadasRepetidas() throws Exception {
        Cliente c1 = salvarAtivo("Ativo Um", "idemp1@exemplo.com");
        Cliente c2 = salvarAtivo("Ativo Dois", "idemp2@exemplo.com");
        Cliente naoAfetado = salvarInativo("Nao Afetado", "idemp.fora@exemplo.com");
        String payload = payloadLote(List.of(c1.getId(), c2.getId()));

        for (int chamada = 0; chamada < 2; chamada++) {
            executarPatchReativarLote(payload)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProcessados").value(2))
                    .andExpect(jsonPath("$.idsReativados", hasSize(2)))
                    .andExpect(jsonPath("$.idsReativados[0]").value(c1.getId()))
                    .andExpect(jsonPath("$.idsReativados[1]").value(c2.getId()));
        }

        assertTrue(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(naoAfetado.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve reativar lote na primeira chamada e manter idempotência na segunda chamada (CLI-30 AC-2)")
    void deveReativarLoteInativoEManterIdempotenciaNaSegundaChamada() throws Exception {
        Cliente c1 = salvarInativo("Inativo Um", "idemp.reat1@exemplo.com");
        Cliente c2 = salvarInativo("Inativo Dois", "idemp.reat2@exemplo.com");
        String payload = payloadLote(List.of(c1.getId(), c2.getId()));

        for (int chamada = 0; chamada < 2; chamada++) {
            executarPatchReativarLote(payload)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProcessados").value(2))
                    .andExpect(jsonPath("$.idsReativados", hasSize(2)))
                    .andExpect(jsonPath("$.idsReativados[0]").value(c1.getId()))
                    .andExpect(jsonPath("$.idsReativados[1]").value(c2.getId()));
        }

        assertTrue(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve desduplicar IDs repetidos preservando a ordem da primeira ocorrência (CLI-30 AC-3)")
    void deveDesduplicarIdentificadoresPreservandoOrdemDaPrimeiraOcorrencia() throws Exception {
        Cliente c1 = salvarInativo("Cliente Um", "dup1@exemplo.com");
        Cliente c2 = salvarInativo("Cliente Dois", "dup2@exemplo.com");
        Cliente c3 = salvarInativo("Cliente Tres", "dup3@exemplo.com");

        executarPatchReativarLote(payloadLote(List.of(c3.getId(), c1.getId(), c3.getId(), c2.getId(), c1.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(3))
                .andExpect(jsonPath("$.idsReativados", hasSize(3)))
                .andExpect(jsonPath("$.idsReativados[0]").value(c3.getId()))
                .andExpect(jsonPath("$.idsReativados[1]").value(c1.getId()))
                .andExpect(jsonPath("$.idsReativados[2]").value(c2.getId()));

        assertTrue(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c3.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve processar e reativar com sucesso lote exato de 100 clientes (CLI-30 AC-4)")
    void deveReativarComSucessoExatamente100ClientesDistintos() throws Exception {
        Cliente foraDoLote = salvarInativo("Fora do Lote", "fora.100@exemplo.com");
        List<Cliente> clientes = salvarClientesAtivosEmLote(100, "lote100");
        for (int i = 0; i < clientes.size(); i++) {
            if (i % 2 == 0) {
                service.inativar(clientes.get(i).getId());
            }
        }
        List<Long> ids = clientes.stream().map(Cliente::getId).toList();

        ResultActions resultado = executarPatchReativarLote(payloadLote(ids))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(100))
                .andExpect(jsonPath("$.idsReativados", hasSize(100)));

        for (int i = 0; i < ids.size(); i++) {
            resultado.andExpect(jsonPath("$.idsReativados[" + i + "]").value(ids.get(i)));
        }

        for (Cliente cliente : clientes) {
            assertTrue(repository.findById(cliente.getId()).orElseThrow().isAtivo());
        }
        assertFalse(repository.findById(foraDoLote.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve executar rollback atômico e retornar HTTP 404 ProblemDetail quando houver ID inexistente (CLI-30 AC-5)")
    void deveRealizarRollbackAtomicoCom404ProblemDetailQuandoHouverIdInexistente() throws Exception {
        Cliente c1 = salvarInativo("Cliente Um", "atom1@exemplo.com");
        Cliente c2 = salvarAtivo("Cliente Dois", "atom2@exemplo.com");
        Cliente c3 = salvarInativo("Cliente Tres", "atom3@exemplo.com");
        long idInexistente = calcularIdInexistente(c1, c2, c3);
        long ativosAntes = repository.countByAtivo(true);
        long inativosAntes = repository.countByAtivo(false);

        executarPatchReativarLote(payloadLote(List.of(c1.getId(), c2.getId(), idInexistente, c3.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty());

        assertEquals(ativosAntes, repository.countByAtivo(true));
        assertEquals(inativosAntes, repository.countByAtivo(false));
        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c3.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem alterar registros quando campo ids estiver ausente (CLI-30 AC-6)")
    void deveRetornar400SemAlterarRegistrosQuandoCampoIdsEstiverAusente() throws Exception {
        Cliente c1 = salvarInativo("Inativo", "ausente.inativo@exemplo.com");
        Cliente c2 = salvarAtivo("Ativo", "ausente.ativo@exemplo.com");
        assertPatchReativarLoteInvalidoPreservaEstado("{}", List.of(c1, c2));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem alterar registros quando campo ids for nulo (CLI-30 AC-6)")
    void deveRetornar400SemAlterarRegistrosQuandoCampoIdsForNulo() throws Exception {
        Cliente c1 = salvarInativo("Inativo", "nulo.inativo@exemplo.com");
        Cliente c2 = salvarAtivo("Ativo", "nulo.ativo@exemplo.com");
        assertPatchReativarLoteInvalidoPreservaEstado("{\"ids\":null}", List.of(c1, c2));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem alterar registros quando lista ids estiver vazia (CLI-30 AC-6)")
    void deveRetornar400SemAlterarRegistrosQuandoListaIdsEstiverVazia() throws Exception {
        Cliente c1 = salvarInativo("Inativo", "vazia.inativo@exemplo.com");
        Cliente c2 = salvarAtivo("Ativo", "vazia.ativo@exemplo.com");
        assertPatchReativarLoteInvalidoPreservaEstado(payloadLote(List.of()), List.of(c1, c2));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem alterar registros quando lista ids contiver elemento nulo (CLI-30 AC-7)")
    void deveRetornar400SemAlterarRegistrosQuandoListaIdsContiverElementoNulo() throws Exception {
        Cliente c1 = salvarInativo("Inativo Um", "itemnulo1@exemplo.com");
        Cliente c2 = salvarAtivo("Ativo Dois", "itemnulo2@exemplo.com");
        Cliente c3 = salvarInativo("Inativo Tres", "itemnulo3@exemplo.com");
        assertPatchReativarLoteInvalidoPreservaEstado(
                payloadLote(Arrays.asList(c1.getId(), null, c3.getId())),
                List.of(c1, c2, c3));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem alterar registros quando lote possuir 101 elementos distintos (CLI-30 AC-8)")
    void deveRetornar400SemAlterarRegistrosQuandoLotePossuir101ElementosDistintos() throws Exception {
        List<Cliente> clientes = salvarClientesAtivosEmLote(101, "acima100");
        for (int i = 0; i < clientes.size(); i++) {
            if (i % 2 == 0) {
                service.inativar(clientes.get(i).getId());
            }
        }
        List<Long> ids = clientes.stream().map(Cliente::getId).toList();

        assertPatchReativarLoteInvalidoPreservaEstado(payloadLote(ids), clientes);
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 antes da desduplicação quando lote possuir 101 elementos com duplicatas (CLI-30 AC-8)")
    void deveRetornar400AntesDaDesduplicacaoQuandoLotePossuir101ElementosComDuplicatas() throws Exception {
        Cliente c1 = salvarInativo("Cliente Um", "limite.dup1@exemplo.com");
        Cliente c2 = salvarInativo("Cliente Dois", "limite.dup2@exemplo.com");
        List<Long> idsComDuplicatas = new ArrayList<>(101);
        for (int i = 0; i < 101; i++) {
            idsComDuplicatas.add(i % 2 == 0 ? c1.getId() : c2.getId());
        }

        assertPatchReativarLoteInvalidoPreservaEstado(payloadLote(idsComDuplicatas), List.of(c1, c2));
    }

    @Test
    @DisplayName("Não deve regredir o endpoint PATCH /api/v1/clientes/{id}/reativar")
    void naoDeveRegredirReativacaoIndividualPorId() throws Exception {
        Cliente inativo = salvarInativo("Cliente Individual", "individual@exemplo.com");
        Instant criadoEmOriginal = inativo.getCriadoEm();
        long idInexistente = calcularIdInexistente(inativo);

        mvc.perform(patch("/api/v1/clientes/{id}/reativar", inativo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(inativo.getId()))
                .andExpect(jsonPath("$.nome").value("Cliente Individual"))
                .andExpect(jsonPath("$.email").value("individual@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        assertTrue(repository.findById(inativo.getId()).orElseThrow().isAtivo());

        mvc.perform(patch("/api/v1/clientes/{id}/reativar", inativo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(inativo.getId()))
                .andExpect(jsonPath("$.ativo").value(true));

        mvc.perform(patch("/api/v1/clientes/{id}/reativar", idInexistente))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Cliente %d não encontrado".formatted(idInexistente)));
    }

    @Test
    @DisplayName("Não deve regredir o endpoint PATCH /api/v1/clientes/inativar-lote")
    void naoDeveRegredirInativacaoEmLote() throws Exception {
        Cliente c1 = salvarAtivo("Ativo Um", "inativar.reg1@exemplo.com");
        Cliente c2 = salvarAtivo("Ativo Dois", "inativar.reg2@exemplo.com");
        Cliente foraDoLote = salvarAtivo("Fora do Lote", "inativar.reg.fora@exemplo.com");
        long idInexistente = calcularIdInexistente(c1, c2, foraDoLote);

        executarPatchInativarLote(payloadLote(List.of(c1.getId(), c2.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(2))
                .andExpect(jsonPath("$.idsInativados", hasSize(2)))
                .andExpect(jsonPath("$.idsInativados[0]").value(c1.getId()))
                .andExpect(jsonPath("$.idsInativados[1]").value(c2.getId()));

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(foraDoLote.getId()).orElseThrow().isAtivo());

        executarPatchInativarLote(payloadLote(List.of(foraDoLote.getId(), idInexistente)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty());

        assertTrue(repository.findById(foraDoLote.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve integrar ciclo completo entre inativar-lote, reativar-lote e reativação individual sem conflito de rotas")
    void deveIntegrarCicloCompletoEntreInativarLoteReativarLoteEReativarIndividual() throws Exception {
        Cliente c1 = salvarAtivo("Ciclo Um", "ciclo1@exemplo.com");
        Cliente c2 = salvarAtivo("Ciclo Dois", "ciclo2@exemplo.com");
        Cliente c3 = salvarAtivo("Ciclo Tres", "ciclo3@exemplo.com");

        executarPatchInativarLote(payloadLote(List.of(c1.getId(), c2.getId(), c3.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(3));

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c3.getId()).orElseThrow().isAtivo());

        executarPatchReativarLote(payloadLote(List.of(c2.getId(), c1.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(2))
                .andExpect(jsonPath("$.idsReativados", hasSize(2)))
                .andExpect(jsonPath("$.idsReativados[0]").value(c2.getId()))
                .andExpect(jsonPath("$.idsReativados[1]").value(c1.getId()));

        assertTrue(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c3.getId()).orElseThrow().isAtivo());

        mvc.perform(patch("/api/v1/clientes/{id}/reativar", c3.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(c3.getId()))
                .andExpect(jsonPath("$.ativo").value(true));

        assertTrue(repository.findById(c3.getId()).orElseThrow().isAtivo());
    }
}
