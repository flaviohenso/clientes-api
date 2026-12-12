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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ClienteIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ClienteRepository repository;

    @Autowired
    private ClienteService service;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        repository.save(new Cliente("Cliente Exemplo", "cliente@exemplo.com"));
    }

    private void popularClientesParaContagem() {
        repository.deleteAll();
        for (int i = 1; i <= 5; i++) {
            repository.save(new Cliente("Cliente Ativo " + i, "ativo" + i + "@exemplo.com"));
        }
        for (int i = 1; i <= 3; i++) {
            Cliente inativo = repository.save(new Cliente("Cliente Inativo " + i, "inativo" + i + "@exemplo.com"));
            service.inativar(inativo.getId());
        }
    }

    private Cliente salvarERecarregar(String nome, String email) {
        Cliente salvo = repository.save(new Cliente(nome, email));
        return repository.findById(salvo.getId()).orElseThrow();
    }

    private List<Cliente> salvarClientesAtivosEmLote(int quantidade) {
        List<Cliente> novos = new ArrayList<>(quantidade);
        for (int i = 1; i <= quantidade; i++) {
            novos.add(new Cliente("Cliente Lote " + i, "lote." + i + "@exemplo.com"));
        }
        List<Cliente> salvos = new ArrayList<>(quantidade);
        repository.saveAll(novos).forEach(salvos::add);
        return salvos;
    }

    private static String payloadEmail(String email) {
        return "{\"email\":\"%s\"}".formatted(email);
    }

    private static String payloadInativarLote(List<Long> ids) {
        String itens = ids.stream()
                .map(id -> id == null ? "null" : id.toString())
                .collect(Collectors.joining(", "));
        return "{\"ids\":[%s]}".formatted(itens);
    }

    private static String emailValidoComTamanho(int tamanhoTotal) {
        String prefixo = "a".repeat(50) + "@" + "b".repeat(50) + ".";
        String sufixo = ".com";
        int restante = tamanhoTotal - prefixo.length() - sufixo.length();
        return prefixo + "c".repeat(restante) + sufixo;
    }

    private ResultActions executarPatchEmail(Long id, String payloadJson) throws Exception {
        return mvc.perform(patch("/api/v1/clientes/{id}/email", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadJson));
    }

    private ResultActions executarPatchInativarLote(String payloadJson) throws Exception {
        return mvc.perform(patch("/api/v1/clientes/inativar-lote")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadJson));
    }

    private void assertPatchEmailInvalidoPreservaEmail(String payloadJson) throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com");

        executarPatchEmail(maria.getId(), payloadJson)
                .andExpect(status().isBadRequest());

        Cliente persistido = repository.findById(maria.getId()).orElseThrow();
        assertEquals("maria@exemplo.com", persistido.getEmail());
    }

    private void assertPatchInativarLoteInvalidoPreservaEstado(String payloadJson, List<Cliente> clientesParaVerificar) throws Exception {
        long ativosAntes = repository.countByAtivo(true);
        long inativosAntes = repository.countByAtivo(false);

        executarPatchInativarLote(payloadJson)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertEquals(ativosAntes, repository.countByAtivo(true));
        assertEquals(inativosAntes, repository.countByAtivo(false));
        for (Cliente cliente : clientesParaVerificar) {
            Cliente persistido = repository.findById(cliente.getId()).orElseThrow();
            assertTrue(persistido.isAtivo());
        }
    }

    @Test
    @DisplayName("Deve retornar cliente correspondente ao filtrar por e-mail exato (AC-1)")
    void deveEncontrarClientePorEmailExato() throws Exception {
        mvc.perform(get("/api/v1/clientes").param("email", "cliente@exemplo.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("cliente@exemplo.com"));
    }

    @Test
    @DisplayName("Deve retornar cliente ao filtrar por e-mail com maiúsculas/minúsculas (AC-2)")
    void deveEncontrarClientePorEmailIgnorandoMaiusculasEMinusculas() throws Exception {
        mvc.perform(get("/api/v1/clientes").param("email", "CLIENTE@EXEMPLO.COM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("cliente@exemplo.com"));
    }

    @Test
    @DisplayName("Deve retornar lista vazia ao filtrar por e-mail inexistente (AC-3)")
    void deveRetornarListaVaziaParaEmailInexistente() throws Exception {
        mvc.perform(get("/api/v1/clientes").param("email", "inexistente@exemplo.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 ProblemDetail para e-mail com formato inválido (AC-4)")
    void deveRetornar400ParaEmailComFormatoInvalido() throws Exception {
        mvc.perform(get("/api/v1/clientes").param("email", "email-invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Não deve retornar cliente ao buscar por trecho parcial de e-mail válido (AC-5)")
    void naoDeveRetornarClienteParaTrechoParcialDeEmail() throws Exception {
        mvc.perform(get("/api/v1/clientes").param("email", "cliente@exemplo.co"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    @DisplayName("Deve reativar cliente inativo com sucesso e retornar HTTP 200 (AC-1)")
    void deveReativarClienteInativoComSucesso() throws Exception {
        repository.deleteAll();
        Cliente inativo = repository.save(new Cliente("Cliente Inativo", "inativo@exemplo.com"));
        service.inativar(inativo.getId());

        mvc.perform(patch("/api/v1/clientes/{id}/reativar", inativo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(inativo.getId()))
                .andExpect(jsonPath("$.ativo").value(true));

        mvc.perform(get("/api/v1/clientes/{id}", inativo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    @DisplayName("Deve manter status ativo de forma idempotente ao reativar cliente já ativo (AC-2)")
    void deveReativarClienteJaAtivoDeFormaIdempotente() throws Exception {
        Cliente ativo = repository.save(new Cliente("Cliente Ativo", "ativo@exemplo.com"));

        mvc.perform(patch("/api/v1/clientes/{id}/reativar", ativo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ativo.getId()))
                .andExpect(jsonPath("$.ativo").value(true));

        mvc.perform(patch("/api/v1/clientes/{id}/reativar", ativo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ativo.getId()))
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    @DisplayName("Deve retornar HTTP 404 ProblemDetail ao tentar reativar cliente com id inexistente (AC-3)")
    void deveRetornar404AoReativarClienteInexistente() throws Exception {
        mvc.perform(patch("/api/v1/clientes/{id}/reativar", 999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Cliente 999 não encontrado"));
    }

    @Test
    @DisplayName("Deve retornar apenas clientes ativos ao filtrar por ativo=true (AC-4)")
    void deveListarApenasClientesAtivosComFiltroAtivoTrue() throws Exception {
        repository.deleteAll();
        Cliente ativo = repository.save(new Cliente("Cliente Ativo", "ativo@exemplo.com"));
        Cliente inativo = repository.save(new Cliente("Cliente Inativo", "inativo@exemplo.com"));
        service.inativar(inativo.getId());

        mvc.perform(get("/api/v1/clientes").param("ativo", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(ativo.getId()))
                .andExpect(jsonPath("$.content[0].ativo").value(true));
    }

    @Test
    @DisplayName("Deve retornar apenas clientes inativos ao filtrar por ativo=false (AC-5)")
    void deveListarApenasClientesInativosComFiltroAtivoFalse() throws Exception {
        repository.deleteAll();
        Cliente ativo = repository.save(new Cliente("Cliente Ativo", "ativo@exemplo.com"));
        Cliente inativo = repository.save(new Cliente("Cliente Inativo", "inativo@exemplo.com"));
        service.inativar(inativo.getId());

        mvc.perform(get("/api/v1/clientes").param("ativo", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(inativo.getId()))
                .andExpect(jsonPath("$.content[0].ativo").value(false));
    }

    @Test
    @DisplayName("Deve listar todos os clientes quando o parâmetro ativo não for informado (AC-6)")
    void deveListarTodosOsClientesSemFiltroAtivo() throws Exception {
        repository.deleteAll();
        Cliente ativo = repository.save(new Cliente("Cliente Ativo", "ativo@exemplo.com"));
        Cliente inativo = repository.save(new Cliente("Cliente Inativo", "inativo@exemplo.com"));
        service.inativar(inativo.getId());

        mvc.perform(get("/api/v1/clientes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    @DisplayName("Deve retornar contagem total de clientes sem filtro de status ativo (AC-1)")
    void deveRetornarContagemTotalDeClientesSemFiltro() throws Exception {
        popularClientesParaContagem();

        mvc.perform(get("/api/v1/clientes/contagem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(8));
    }

    @Test
    @DisplayName("Deve retornar contagem apenas de clientes ativos quando ativo=true (AC-2)")
    void deveRetornarContagemDeClientesAtivos() throws Exception {
        popularClientesParaContagem();

        mvc.perform(get("/api/v1/clientes/contagem").param("ativo", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(5));
    }

    @Test
    @DisplayName("Deve retornar contagem apenas de clientes inativos quando ativo=false (AC-3)")
    void deveRetornarContagemDeClientesInativos() throws Exception {
        popularClientesParaContagem();

        mvc.perform(get("/api/v1/clientes/contagem").param("ativo", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3));
    }

    @Test
    @DisplayName("Deve retornar contagem zero quando a base de clientes estiver vazia (AC-4)")
    void deveRetornarContagemZeroQuandoBaseEstiverVazia() throws Exception {
        repository.deleteAll();

        mvc.perform(get("/api/v1/clientes/contagem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 Bad Request quando parâmetro ativo for inválido (AC-5)")
    void deveRetornar400QuandoParametroAtivoForInvalido() throws Exception {
        mvc.perform(get("/api/v1/clientes/contagem").param("ativo", "invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve retornar existe=true para e-mail cadastrado com correspondência exata (CLI-27 AC-1)")
    void deveRetornarExisteTrueParaEmailCadastrado() throws Exception {
        repository.save(new Cliente("Maria", "maria@exemplo.com"));

        mvc.perform(get("/api/v1/clientes/email-existe").param("email", "maria@exemplo.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(true));
    }

    @Test
    @DisplayName("Deve retornar existe=false para e-mail inexistente (CLI-27 AC-2)")
    void deveRetornarExisteFalseParaEmailInexistente() throws Exception {
        repository.save(new Cliente("Maria", "maria@exemplo.com"));

        mvc.perform(get("/api/v1/clientes/email-existe").param("email", "naoexiste@exemplo.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(false));
    }

    @Test
    @DisplayName("Deve retornar existe=true ignorando maiúsculas e minúsculas (CLI-27 AC-3)")
    void deveRetornarExisteTrueIgnorandoCaixa() throws Exception {
        repository.save(new Cliente("Maria", "maria@exemplo.com"));

        mvc.perform(get("/api/v1/clientes/email-existe").param("email", "MARIA@Exemplo.COM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(true));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 quando o parâmetro email não for informado (CLI-27 AC-4)")
    void deveRetornar400QuandoEmailNaoInformado() throws Exception {
        mvc.perform(get("/api/v1/clientes/email-existe"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 quando o parâmetro email estiver em branco (CLI-27)")
    void deveRetornar400QuandoEmailEmBranco() throws Exception {
        mvc.perform(get("/api/v1/clientes/email-existe").param("email", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve atualizar apenas o e-mail preservando nome, ativo e criadoEm (CLI-28 AC-1)")
    void deveAtualizarEmailComSucessoPreservandoNomeAtivoECriadoEm() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com");
        Instant criadoEmOriginal = maria.getCriadoEm();

        executarPatchEmail(maria.getId(), payloadEmail("maria.nova@exemplo.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(maria.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria.nova@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        Cliente atualizado = repository.findById(maria.getId()).orElseThrow();
        assertEquals("maria.nova@exemplo.com", atualizado.getEmail());
        assertEquals("Maria Silva", atualizado.getNome());
        assertTrue(atualizado.isAtivo());
        assertEquals(criadoEmOriginal, atualizado.getCriadoEm());
    }

    @Test
    @DisplayName("Deve remover espaços laterais do e-mail antes da persistência (CLI-28 AC-2)")
    void deveRemoverEspacosLateraisAntesDeValidarDuplicidadeEPersistir() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com");
        Instant criadoEmOriginal = maria.getCriadoEm();

        executarPatchEmail(maria.getId(), payloadEmail("  nova.com.espacos@exemplo.com  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(maria.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("nova.com.espacos@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        Cliente atualizado = repository.findById(maria.getId()).orElseThrow();
        assertEquals("nova.com.espacos@exemplo.com", atualizado.getEmail());
        assertEquals("Maria Silva", atualizado.getNome());
        assertTrue(atualizado.isAtivo());
        assertEquals(criadoEmOriginal, atualizado.getCriadoEm());
    }

    @Test
    @DisplayName("Deve retornar 409 Conflict após trim quando e-mail com espaços laterais já pertencer a outro cliente (CLI-28 AC-2)")
    void deveRejeitar409QuandoNovoEmailComEspacosLateraisPertencerAOutroCliente() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com");
        salvarERecarregar("Outro Cliente", "Outro.Cliente@Exemplo.com");

        executarPatchEmail(maria.getId(), payloadEmail("  outro.cliente@exemplo.com  "))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").isNotEmpty());

        Cliente persistido = repository.findById(maria.getId()).orElseThrow();
        assertEquals("maria@exemplo.com", persistido.getEmail());
    }

    @Test
    @DisplayName("Deve tratar atualização com mesmo e-mail case-insensitive de forma idempotente retornando 200 OK (CLI-28 AC-3)")
    void deveTratarAtualizacaoComMesmoEmailCaseInsensitiveDeFormaIdempotente() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com");
        Instant criadoEmOriginal = maria.getCriadoEm();

        executarPatchEmail(maria.getId(), payloadEmail("MARIA@EXEMPLO.COM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(maria.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        Cliente atualizado = repository.findById(maria.getId()).orElseThrow();
        assertTrue("maria@exemplo.com".equalsIgnoreCase(atualizado.getEmail()));
        assertEquals("Maria Silva", atualizado.getNome());
        assertTrue(atualizado.isAtivo());
        assertEquals(criadoEmOriginal, atualizado.getCriadoEm());
    }

    @Test
    @DisplayName("Deve permitir alteração de e-mail de cliente inativo mantendo ativo=false (CLI-28 AC-4)")
    void deveAtualizarEmailDeClienteInativoMantendoAtivoFalse() throws Exception {
        Cliente salvo = repository.save(new Cliente("João Souza", "joao@exemplo.com"));
        service.inativar(salvo.getId());
        Cliente joaoInativo = repository.findById(salvo.getId()).orElseThrow();
        Instant criadoEmOriginal = joaoInativo.getCriadoEm();
        assertFalse(joaoInativo.isAtivo());

        executarPatchEmail(joaoInativo.getId(), payloadEmail("joao.atualizado@exemplo.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(joaoInativo.getId()))
                .andExpect(jsonPath("$.nome").value("João Souza"))
                .andExpect(jsonPath("$.email").value("joao.atualizado@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        Cliente atualizado = repository.findById(joaoInativo.getId()).orElseThrow();
        assertEquals("joao.atualizado@exemplo.com", atualizado.getEmail());
        assertEquals("João Souza", atualizado.getNome());
        assertFalse(atualizado.isAtivo());
        assertEquals(criadoEmOriginal, atualizado.getCriadoEm());
    }

    @Test
    @DisplayName("Deve retornar 409 Conflict ProblemDetail por duplicidade case-insensitive preservando e-mail original (CLI-28 AC-5)")
    void deveRetornar409ConflictProblemDetailPorDuplicidadeCaseInsensitive() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com");
        salvarERecarregar("Outro Cliente", "Outro.Cliente@Exemplo.com");

        executarPatchEmail(maria.getId(), payloadEmail("outro.cliente@exemplo.com"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").isNotEmpty());

        Cliente persistido = repository.findById(maria.getId()).orElseThrow();
        assertEquals("maria@exemplo.com", persistido.getEmail());
    }

    @Test
    @DisplayName("Deve retornar 404 Not Found ProblemDetail quando id não existir (CLI-28 AC-6)")
    void deveRetornar404NotFoundProblemDetailParaClienteInexistente() throws Exception {
        executarPatchEmail(999L, payloadEmail("qualquer@exemplo.com"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Cliente 999 não encontrado"));
    }

    @Test
    @DisplayName("Deve retornar 404 Not Found para id inexistente mesmo quando e-mail pertencer a terceiro (CLI-28 AC-6)")
    void deveRetornar404MesmoQuandoEmailPertencerATerceiroParaIdInexistente() throws Exception {
        assertTrue(repository.existsByEmailIgnoreCase("cliente@exemplo.com"));

        executarPatchEmail(999L, payloadEmail("cliente@exemplo.com"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Cliente 999 não encontrado"));
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request e preservar e-mail quando campo email estiver ausente (CLI-28 AC-7)")
    void deveRetornar400EPreservarEmailQuandoCampoEmailEstiverAusente() throws Exception {
        assertPatchEmailInvalidoPreservaEmail("{}");
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request e preservar e-mail quando campo email for nulo (CLI-28 AC-7)")
    void deveRetornar400EPreservarEmailQuandoCampoEmailForNulo() throws Exception {
        assertPatchEmailInvalidoPreservaEmail("{\"email\":null}");
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request e preservar e-mail quando campo email for vazio (CLI-28 AC-7)")
    void deveRetornar400EPreservarEmailQuandoCampoEmailForVazio() throws Exception {
        assertPatchEmailInvalidoPreservaEmail(payloadEmail(""));
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request e preservar e-mail quando campo email contiver apenas espaços (CLI-28 AC-7)")
    void deveRetornar400EPreservarEmailQuandoCampoEmailContiverApenasEspacos() throws Exception {
        assertPatchEmailInvalidoPreservaEmail(payloadEmail("   "));
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request e preservar e-mail quando e-mail tiver formato inválido (CLI-28 AC-8)")
    void deveRetornar400EPreservarEmailQuandoEmailTiverFormatoInvalido() throws Exception {
        assertPatchEmailInvalidoPreservaEmail(payloadEmail("email-invalido"));
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request e preservar e-mail quando e-mail válido possuir 161 caracteres (CLI-28 AC-9)")
    void deveRetornar400EPreservarEmailQuandoEmailTiver161Caracteres() throws Exception {
        assertPatchEmailInvalidoPreservaEmail(payloadEmail(emailValidoComTamanho(161)));
    }

    @Test
    @DisplayName("Deve atualizar e-mail válido com exatos 160 caracteres retornando 200 OK (CLI-28 AC-10)")
    void deveAtualizarEmailValidoComExatos160CaracteresRetornando200() throws Exception {
        Cliente maria = salvarERecarregar("Maria Silva", "maria@exemplo.com");
        Instant criadoEmOriginal = maria.getCriadoEm();
        String email160 = emailValidoComTamanho(160);

        executarPatchEmail(maria.getId(), payloadEmail(email160))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(maria.getId()))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value(email160))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEmOriginal.toString()));

        Cliente atualizado = repository.findById(maria.getId()).orElseThrow();
        assertEquals(email160, atualizado.getEmail());
        assertEquals("Maria Silva", atualizado.getNome());
        assertTrue(atualizado.isAtivo());
        assertEquals(criadoEmOriginal, atualizado.getCriadoEm());
    }

    @Test
    @DisplayName("Deve inativar lote de clientes ativos com sucesso e persistir ativo=false (CLI-29 AC-1)")
    void deveInativarLoteDeClientesAtivosComSucesso() throws Exception {
        Cliente naoAfetado = salvarERecarregar("Cliente Nao Afetado", "nao.afetado@exemplo.com");
        Cliente c1 = salvarERecarregar("Cliente Um", "lote.um@exemplo.com");
        Cliente c2 = salvarERecarregar("Cliente Dois", "lote.dois@exemplo.com");
        Cliente c3 = salvarERecarregar("Cliente Tres", "lote.tres@exemplo.com");

        executarPatchInativarLote(payloadInativarLote(List.of(c1.getId(), c2.getId(), c3.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(3))
                .andExpect(jsonPath("$.idsInativados", hasSize(3)))
                .andExpect(jsonPath("$.idsInativados[0]").value(c1.getId()))
                .andExpect(jsonPath("$.idsInativados[1]").value(c2.getId()))
                .andExpect(jsonPath("$.idsInativados[2]").value(c3.getId()));

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c2.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c3.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(naoAfetado.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve processar lote de forma idempotente quando cliente já estiver inativo (CLI-29 AC-2)")
    void deveInativarLoteDeFormaIdempotenteComClienteJaInativo() throws Exception {
        Cliente ativo = salvarERecarregar("Cliente Ativo", "idemp.ativo@exemplo.com");
        Cliente jaInativo = salvarERecarregar("Cliente Ja Inativo", "idemp.inativo@exemplo.com");
        service.inativar(jaInativo.getId());
        assertFalse(repository.findById(jaInativo.getId()).orElseThrow().isAtivo());

        executarPatchInativarLote(payloadInativarLote(List.of(ativo.getId(), jaInativo.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(2))
                .andExpect(jsonPath("$.idsInativados", hasSize(2)))
                .andExpect(jsonPath("$.idsInativados[0]").value(ativo.getId()))
                .andExpect(jsonPath("$.idsInativados[1]").value(jaInativo.getId()));

        assertFalse(repository.findById(ativo.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(jaInativo.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve desduplicar identificadores repetidos preservando a ordem da primeira ocorrência (CLI-29 AC-3)")
    void deveDesduplicarIdentificadoresRepetidosNoLote() throws Exception {
        Cliente c1 = salvarERecarregar("Cliente Um", "dup1@exemplo.com");
        Cliente c2 = salvarERecarregar("Cliente Dois", "dup2@exemplo.com");

        executarPatchInativarLote(payloadInativarLote(List.of(c1.getId(), c2.getId(), c1.getId(), c2.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(2))
                .andExpect(jsonPath("$.idsInativados", hasSize(2)))
                .andExpect(jsonPath("$.idsInativados[0]").value(c1.getId()))
                .andExpect(jsonPath("$.idsInativados[1]").value(c2.getId()));

        assertFalse(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertFalse(repository.findById(c2.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve garantir atomicidade com HTTP 404 ProblemDetail sem alterar clientes quando houver ID inexistente no lote (CLI-29 AC-4)")
    void deveGarantirAtomicidadeCom404ProblemDetailQuandoHouverIdInexistenteNoLote() throws Exception {
        Cliente c1 = salvarERecarregar("Cliente Um", "atom1@exemplo.com");
        Cliente c2 = salvarERecarregar("Cliente Dois", "atom2@exemplo.com");
        long idInexistente = Math.max(999L, c2.getId() + 100L);
        assertFalse(repository.existsById(idInexistente));
        long ativosAntes = repository.countByAtivo(true);
        long inativosAntes = repository.countByAtivo(false);

        executarPatchInativarLote(payloadInativarLote(List.of(c1.getId(), idInexistente, c2.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty());

        assertEquals(ativosAntes, repository.countByAtivo(true));
        assertEquals(inativosAntes, repository.countByAtivo(false));
        assertTrue(repository.findById(c1.getId()).orElseThrow().isAtivo());
        assertTrue(repository.findById(c2.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem efeitos colaterais quando campo ids estiver ausente (CLI-29 AC-5)")
    void deveRetornar400SemEfeitosColateraisQuandoCampoIdsEstiverAusente() throws Exception {
        Cliente c1 = salvarERecarregar("Cliente Ativo", "ausente@exemplo.com");
        assertPatchInativarLoteInvalidoPreservaEstado("{}", List.of(c1));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem efeitos colaterais quando campo ids for nulo (CLI-29 AC-5)")
    void deveRetornar400SemEfeitosColateraisQuandoCampoIdsForNulo() throws Exception {
        Cliente c1 = salvarERecarregar("Cliente Ativo", "nulo@exemplo.com");
        assertPatchInativarLoteInvalidoPreservaEstado("{\"ids\":null}", List.of(c1));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem efeitos colaterais quando lista ids estiver vazia (CLI-29 AC-5)")
    void deveRetornar400SemEfeitosColateraisQuandoListaIdsEstiverVazia() throws Exception {
        Cliente c1 = salvarERecarregar("Cliente Ativo", "vazio@exemplo.com");
        assertPatchInativarLoteInvalidoPreservaEstado(payloadInativarLote(List.of()), List.of(c1));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem efeitos colaterais quando lista ids contiver item nulo (CLI-29 AC-6)")
    void deveRetornar400SemEfeitosColateraisQuandoListaIdsContiverItemNulo() throws Exception {
        Cliente c1 = salvarERecarregar("Cliente Ativo", "itemnulo@exemplo.com");
        assertPatchInativarLoteInvalidoPreservaEstado(
                payloadInativarLote(Arrays.asList(c1.getId(), null)),
                List.of(c1));
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 sem efeitos colaterais quando lote possuir 101 identificadores (CLI-29 AC-7)")
    void deveRetornar400SemEfeitosColateraisQuandoLotePossuir101Identificadores() throws Exception {
        List<Cliente> clientes = salvarClientesAtivosEmLote(101);
        List<Long> ids = clientes.stream().map(Cliente::getId).toList();

        assertPatchInativarLoteInvalidoPreservaEstado(payloadInativarLote(ids), clientes);
    }

    @Test
    @DisplayName("Deve retornar HTTP 400 antes da desduplicação quando lote possuir 101 itens com duplicatas (CLI-29 AC-7)")
    void deveRetornar400AntesDaDesduplicacaoQuandoLotePossuir101ItensComDuplicatas() throws Exception {
        Cliente c1 = salvarERecarregar("Cliente Um", "limite.dup1@exemplo.com");
        Cliente c2 = salvarERecarregar("Cliente Dois", "limite.dup2@exemplo.com");
        List<Long> idsComDuplicatas = new ArrayList<>(101);
        for (int i = 0; i < 101; i++) {
            idsComDuplicatas.add(i % 2 == 0 ? c1.getId() : c2.getId());
        }

        assertPatchInativarLoteInvalidoPreservaEstado(payloadInativarLote(idsComDuplicatas), List.of(c1, c2));
    }

    @Test
    @DisplayName("Deve processar e inativar com sucesso exatamente 100 clientes distintos (CLI-29 AC-8)")
    void deveInativarComSucessoExatamente100ClientesDistintos() throws Exception {
        Cliente naoAfetado = salvarERecarregar("Cliente Fora do Lote", "fora.lote@exemplo.com");
        List<Cliente> clientes = salvarClientesAtivosEmLote(100);
        List<Long> ids = clientes.stream().map(Cliente::getId).toList();

        ResultActions resultado = executarPatchInativarLote(payloadInativarLote(ids))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessados").value(100))
                .andExpect(jsonPath("$.idsInativados", hasSize(100)));

        for (int i = 0; i < ids.size(); i++) {
            resultado.andExpect(jsonPath("$.idsInativados[" + i + "]").value(ids.get(i)));
        }

        for (Cliente cliente : clientes) {
            assertFalse(repository.findById(cliente.getId()).orElseThrow().isAtivo());
        }
        assertTrue(repository.findById(naoAfetado.getId()).orElseThrow().isAtivo());
    }

    private ResultActions executarPostBuscarLote(String payloadJson) throws Exception {
        return mvc.perform(post("/api/v1/clientes/buscar-lote")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadJson));
    }

    @Test
    @DisplayName("Deve consultar lote preservando ordem da primeira ocorrência e deduplicando IDs (CLI-36 AC-1)")
    void deveBuscarLotePreservandoOrdemComDuplicatasESemFiltroAtivos() throws Exception {
        Cliente ativo = salvarERecarregar("Cliente Ativo", "busca.ativo@exemplo.com");
        Cliente inativo = salvarERecarregar("Cliente Inativo", "busca.inativo@exemplo.com");
        service.inativar(inativo.getId());
        long idInexistente = Math.max(99L, inativo.getId() + 100L);

        String payload = payloadInativarLote(List.of(inativo.getId(), idInexistente, ativo.getId(), inativo.getId()));

        executarPostBuscarLote(payload)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encontrados", hasSize(2)))
                .andExpect(jsonPath("$.encontrados[0].id").value(inativo.getId()))
                .andExpect(jsonPath("$.encontrados[0].ativo").value(false))
                .andExpect(jsonPath("$.encontrados[1].id").value(ativo.getId()))
                .andExpect(jsonPath("$.encontrados[1].ativo").value(true))
                .andExpect(jsonPath("$.naoEncontrados", hasSize(1)))
                .andExpect(jsonPath("$.naoEncontrados[0]").value(idInexistente))
                .andExpect(jsonPath("$.totalSolicitados").value(3))
                .andExpect(jsonPath("$.totalEncontrados").value(2));
    }

    @Test
    @DisplayName("Deve filtrar apenas clientes ativos quando apenasAtivos=true, excluindo inativos e anonimizados (CLI-36 AC-2)")
    void deveBuscarLoteComApenasAtivosTrueExcluindoInativosEAnonimizados() throws Exception {
        Cliente ativo = salvarERecarregar("Cliente Ativo", "filtro.ativo@exemplo.com");
        Cliente inativo = salvarERecarregar("Cliente Inativo", "filtro.inativo@exemplo.com");
        service.inativar(inativo.getId());
        Cliente anonimizado = salvarERecarregar("Cliente Anonimizado", "filtro.anon@exemplo.com");
        service.anonimizar(anonimizado.getId(), null);

        String payload = "{\"ids\":[%d, %d, %d], \"apenasAtivos\": true}"
                .formatted(ativo.getId(), inativo.getId(), anonimizado.getId());

        executarPostBuscarLote(payload)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encontrados", hasSize(1)))
                .andExpect(jsonPath("$.encontrados[0].id").value(ativo.getId()))
                .andExpect(jsonPath("$.naoEncontrados", hasSize(2)))
                .andExpect(jsonPath("$.naoEncontrados[0]").value(inativo.getId()))
                .andExpect(jsonPath("$.naoEncontrados[1]").value(anonimizado.getId()))
                .andExpect(jsonPath("$.totalSolicitados").value(3))
                .andExpect(jsonPath("$.totalEncontrados").value(1));
    }

    @Test
    @DisplayName("Deve retornar ativos, inativos e anonimizados quando apenasAtivos=false (CLI-36 AC-1/AC-2)")
    void deveBuscarLoteComApenasAtivosFalseIncluindoInativosEAnonimizados() throws Exception {
        Cliente ativo = salvarERecarregar("Cliente Ativo", "false.ativo@exemplo.com");
        Cliente inativo = salvarERecarregar("Cliente Inativo", "false.inativo@exemplo.com");
        service.inativar(inativo.getId());
        Cliente anonimizado = salvarERecarregar("Cliente Anonimizado", "false.anon@exemplo.com");
        service.anonimizar(anonimizado.getId(), null);

        String payload = "{\"ids\":[%d, %d, %d], \"apenasAtivos\": false}"
                .formatted(anonimizado.getId(), inativo.getId(), ativo.getId());

        executarPostBuscarLote(payload)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encontrados", hasSize(3)))
                .andExpect(jsonPath("$.encontrados[0].id").value(anonimizado.getId()))
                .andExpect(jsonPath("$.encontrados[1].id").value(inativo.getId()))
                .andExpect(jsonPath("$.encontrados[2].id").value(ativo.getId()))
                .andExpect(jsonPath("$.naoEncontrados", hasSize(0)))
                .andExpect(jsonPath("$.totalSolicitados").value(3))
                .andExpect(jsonPath("$.totalEncontrados").value(3));
    }

    @Test
    @DisplayName("Deve retornar 200 OK com encontrados vazio quando nenhum ID existir (CLI-36 AC-3)")
    void deveBuscarLoteComTodosIdsAusentesRetornando200() throws Exception {
        executarPostBuscarLote("{\"ids\":[500001, 500002]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encontrados", hasSize(0)))
                .andExpect(jsonPath("$.naoEncontrados", hasSize(2)))
                .andExpect(jsonPath("$.naoEncontrados[0]").value(500001))
                .andExpect(jsonPath("$.naoEncontrados[1]").value(500002))
                .andExpect(jsonPath("$.totalSolicitados").value(2))
                .andExpect(jsonPath("$.totalEncontrados").value(0));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail para payloads inválidos no buscar-lote (CLI-36 AC-4/AC-5/AC-6)")
    void deveRetornar400ProblemDetailParaPayloadsInvalidosNoBuscarLote() throws Exception {
        executarPostBuscarLote("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        executarPostBuscarLote("{\"ids\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        executarPostBuscarLote("{\"ids\":[1, 0]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        executarPostBuscarLote("{\"ids\":[1, -5]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        executarPostBuscarLote("{\"ids\":[1, null]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve consultar com sucesso exatamente 100 clientes distintos preservando a ordem (CLI-36 AC-7)")
    void deveBuscarLoteComExatamente100ClientesValidos() throws Exception {
        List<Cliente> clientes = salvarClientesAtivosEmLote(100);
        List<Long> ids = clientes.stream().map(Cliente::getId).toList();

        ResultActions resultado = executarPostBuscarLote(payloadInativarLote(ids))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encontrados", hasSize(100)))
                .andExpect(jsonPath("$.naoEncontrados", hasSize(0)))
                .andExpect(jsonPath("$.totalSolicitados").value(100))
                .andExpect(jsonPath("$.totalEncontrados").value(100));

        for (int i = 0; i < ids.size(); i++) {
            resultado.andExpect(jsonPath("$.encontrados[" + i + "].id").value(ids.get(i)));
        }
    }
}
