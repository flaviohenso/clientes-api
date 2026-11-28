package com.example.clientes.controller;

import com.example.clientes.dto.ClienteNomeRequest;
import com.example.clientes.dto.ClienteRequest;
import com.example.clientes.dto.ClienteResponse;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.service.ClienteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClienteController.class)
class ClienteControllerAtualizarNomeTest {

    private static final String ENDPOINT = "/api/v1/clientes/{id}/nome";
    private static final Instant CRIADO_EM_PADRAO = Instant.parse("2026-01-10T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClienteService service;

    @Test
    @DisplayName("Deve atualizar nome de cliente ativo e retornar 200 OK preservando demais campos (AC-1)")
    void deveAtualizarNomeERetornar200PreservandoDemaisCampos() throws Exception {
        ClienteResponse response = new ClienteResponse(
                1L, "Maria Silva", "ana.souza@exemplo.com", true, CRIADO_EM_PADRAO);
        when(service.atualizarNome(1L, new ClienteNomeRequest("Maria Silva"))).thenReturn(response);

        executarPatchNome(1L, payloadNome("Maria Silva"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value("2026-01-10T10:00:00Z"));

        verify(service).atualizarNome(1L, new ClienteNomeRequest("Maria Silva"));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve remover espaços das extremidades preservando espaços internos e retornar 200 OK (AC-2)")
    void deveRemoverEspacosDasExtremidadesERetornar200() throws Exception {
        ClienteResponse response = new ClienteResponse(
                1L, "Maria Silva", "ana.souza@exemplo.com", true, CRIADO_EM_PADRAO);
        when(service.atualizarNome(1L, new ClienteNomeRequest("Maria Silva"))).thenReturn(response);

        executarPatchNome(1L, payloadNome("  Maria Silva  "))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value("2026-01-10T10:00:00Z"));

        verify(service).atualizarNome(1L, new ClienteNomeRequest("Maria Silva"));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve atualizar nome de cliente inativo mantendo ativo=false e retornar 200 OK (AC-3)")
    void deveAtualizarNomeDeClienteInativoMantendoAtivoFalse() throws Exception {
        Instant criadoEm = Instant.parse("2026-01-05T08:30:00Z");
        ClienteResponse response = new ClienteResponse(
                2L, "Carlos Alberto Lima", "carlos@exemplo.com", false, criadoEm);
        when(service.atualizarNome(2L, new ClienteNomeRequest("Carlos Alberto Lima"))).thenReturn(response);

        executarPatchNome(2L, payloadNome("Carlos Alberto Lima"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.nome").value("Carlos Alberto Lima"))
                .andExpect(jsonPath("$.email").value("carlos@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value("2026-01-05T08:30:00Z"));

        verify(service).atualizarNome(2L, new ClienteNomeRequest("Carlos Alberto Lima"));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve tratar atualização com mesmo nome (exato e com espaços) de forma idempotente retornando 200 OK (AC-4)")
    void deveTratarAtualizacaoIdempotenteComMesmoNomeRetornando200() throws Exception {
        ClienteResponse response = new ClienteResponse(
                1L, "Maria Silva", "ana.souza@exemplo.com", true, CRIADO_EM_PADRAO);
        when(service.atualizarNome(1L, new ClienteNomeRequest("Maria Silva"))).thenReturn(response);

        executarPatchNome(1L, payloadNome("Maria Silva"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value("2026-01-10T10:00:00Z"));

        executarPatchNome(1L, payloadNome("  Maria Silva  "))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("ana.souza@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value("2026-01-10T10:00:00Z"));

        verify(service, times(2)).atualizarNome(1L, new ClienteNomeRequest("Maria Silva"));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve aceitar nome com exatos 2 caracteres úteis e retornar 200 OK (AC-5)")
    void deveAceitarNomeCom2CaracteresRetornando200() throws Exception {
        ClienteResponse response = new ClienteResponse(
                1L, "Li", "ana.souza@exemplo.com", true, CRIADO_EM_PADRAO);
        when(service.atualizarNome(1L, new ClienteNomeRequest("Li"))).thenReturn(response);

        executarPatchNome(1L, payloadNome("Li"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Li"));

        verify(service).atualizarNome(1L, new ClienteNomeRequest("Li"));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve aceitar nome com exatos 120 caracteres úteis e retornar 200 OK (AC-5)")
    void deveAceitarNomeCom120CaracteresRetornando200() throws Exception {
        String nome120 = "A".repeat(120);
        ClienteResponse response = new ClienteResponse(
                1L, nome120, "ana.souza@exemplo.com", true, CRIADO_EM_PADRAO);
        when(service.atualizarNome(1L, new ClienteNomeRequest(nome120))).thenReturn(response);

        executarPatchNome(1L, payloadNome(nome120))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value(nome120));

        verify(service).atualizarNome(1L, new ClienteNomeRequest(nome120));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve retornar 404 ProblemDetail quando cliente não existir (AC-6)")
    void deveRetornar404ProblemDetailQuandoClienteNaoEncontrado() throws Exception {
        when(service.atualizarNome(999L, new ClienteNomeRequest("Maria Silva")))
                .thenThrow(new ClienteNaoEncontradoException(999L));

        executarPatchNome(999L, payloadNome("Maria Silva"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Cliente 999 não encontrado"));

        verify(service).atualizarNome(999L, new ClienteNomeRequest("Maria Silva"));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando campo nome estiver ausente (AC-7)")
    void deveRetornar400QuandoNomeAusente() throws Exception {
        executarPatchEsperandoBadRequest("{}");
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando campo nome for nulo (AC-7)")
    void deveRetornar400QuandoNomeNulo() throws Exception {
        executarPatchEsperandoBadRequest("{\"nome\": null}");
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando campo nome estiver vazio (AC-7)")
    void deveRetornar400QuandoNomeVazio() throws Exception {
        executarPatchEsperandoBadRequest(payloadNome(""));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando campo nome contiver apenas espaços (AC-7)")
    void deveRetornar400QuandoNomeApenasEspacos() throws Exception {
        executarPatchEsperandoBadRequest(payloadNome("   "));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando nome tiver menos de 2 caracteres (AC-8)")
    void deveRetornar400QuandoNomeMenorQue2Caracteres() throws Exception {
        executarPatchEsperandoBadRequest(payloadNome("A"));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando nome tiver menos de 2 caracteres úteis após trim (AC-8)")
    void deveRetornar400QuandoNomeMenorQue2CaracteresAposTrim() throws Exception {
        executarPatchEsperandoBadRequest(payloadNome("  A  "));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando nome exceder 120 caracteres (AC-8)")
    void deveRetornar400QuandoNomeExceder120Caracteres() throws Exception {
        executarPatchEsperandoBadRequest(payloadNome("A".repeat(121)));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service para JSON malformado")
    void deveRetornar400QuandoJsonMalformado() throws Exception {
        executarPatchEsperandoBadRequest("{\"nome\": \"Maria\"");
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando campo nome tiver tipo inválido")
    void deveRetornar400QuandoNomeTiverTipoInvalido() throws Exception {
        executarPatchEsperandoBadRequest("{\"nome\": [\"Maria\"]}");
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail sem acionar service quando {id} na URL for inválido")
    void deveRetornar400QuandoIdInvalido() throws Exception {
        mockMvc.perform(patch(ENDPOINT, "abc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadNome("Maria Silva")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").isNotEmpty());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("Deve permitir acesso aberto sem credenciais adicionais ao PATCH /api/v1/clientes/{id}/nome (AC-9)")
    void devePermitirAcessoAbertoSemCredenciais() throws Exception {
        ClienteResponse response = new ClienteResponse(
                1L, "Maria Silva", "ana.souza@exemplo.com", true, CRIADO_EM_PADRAO);
        when(service.atualizarNome(1L, new ClienteNomeRequest("Maria Silva"))).thenReturn(response);

        mockMvc.perform(patch(ENDPOINT, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadNome("Maria Silva")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.nome").value("Maria Silva"));

        verify(service).atualizarNome(1L, new ClienteNomeRequest("Maria Silva"));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("Deve preservar contrato e comportamento de PUT /api/v1/clientes/{id} (AC-9)")
    void devePreservarContratoDePutAtualizar() throws Exception {
        ClienteResponse response = new ClienteResponse(
                1L, "Ana Atualizada", "ana.nova@exemplo.com", true, CRIADO_EM_PADRAO);
        when(service.atualizar(eq(1L), any(ClienteRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/v1/clientes/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Ana Atualizada\", \"email\": \"ana.nova@exemplo.com\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Ana Atualizada"))
                .andExpect(jsonPath("$.email").value("ana.nova@exemplo.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value("2026-01-10T10:00:00Z"));

        verify(service).atualizar(eq(1L), argThat(req ->
                req != null
                        && "Ana Atualizada".equals(req.nome())
                        && "ana.nova@exemplo.com".equals(req.email())));
        verifyNoMoreInteractions(service);
    }

    private ResultActions executarPatchNome(Long id, String payload) throws Exception {
        return mockMvc.perform(patch(ENDPOINT, id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload));
    }

    private void executarPatchEsperandoBadRequest(String payload) throws Exception {
        mockMvc.perform(patch(ENDPOINT, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").isNotEmpty());

        verifyNoInteractions(service);
    }

    private static String payloadNome(String nome) {
        return "{\"nome\": \"" + nome + "\"}";
    }
}
