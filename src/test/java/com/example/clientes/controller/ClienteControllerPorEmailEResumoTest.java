package com.example.clientes.controller;

import com.example.clientes.dto.ClienteContagemResponse;
import com.example.clientes.dto.ClienteEmailExisteResponse;
import com.example.clientes.dto.ClienteResponse;
import com.example.clientes.dto.ClienteResumoResponse;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.exception.GlobalExceptionHandler;
import com.example.clientes.service.ClienteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClienteController.class)
@Import(GlobalExceptionHandler.class)
@ExtendWith(OutputCaptureExtension.class)
class ClienteControllerPorEmailEResumoTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ClienteService service;

    @Test
    @DisplayName("AC-1: Deve aceitar e-mail com espaços laterais e caixa alta, aplicar trim antes da validação e retornar 200 OK")
    void deveBuscarClienteAtivoPorEmailComEspacosLateraisECaixaAlta() throws Exception {
        Instant criadoEm = Instant.parse("2026-01-15T10:30:00Z");
        ClienteResponse resposta = new ClienteResponse(1L, "Maria Silva", "maria@empresa.com", true, criadoEm);
        when(service.buscarPorEmail("MARIA@EMPRESA.COM")).thenReturn(resposta);

        mvc.perform(get("/api/v1/clientes/por-email").param("email", " MARIA@EMPRESA.COM "))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.nome").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm.toString()));

        verify(service).buscarPorEmail("MARIA@EMPRESA.COM");
    }

    @Test
    @DisplayName("AC-2: Deve retornar 200 OK com dados completos para cliente inativo")
    void deveBuscarClienteInativoPorEmail() throws Exception {
        Instant criadoEm = Instant.parse("2026-01-10T08:00:00Z");
        ClienteResponse resposta = new ClienteResponse(2L, "Cliente Inativo", "inativo@empresa.com", false, criadoEm);
        when(service.buscarPorEmail("inativo@empresa.com")).thenReturn(resposta);

        mvc.perform(get("/api/v1/clientes/por-email").param("email", "inativo@empresa.com"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(2L))
                .andExpect(jsonPath("$.nome").value("Cliente Inativo"))
                .andExpect(jsonPath("$.email").value("inativo@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm.toString()));

        verify(service).buscarPorEmail("inativo@empresa.com");
    }

    @Test
    @DisplayName("AC-3: Deve retornar 404 ProblemDetail sem expor o e-mail pesquisado no detail nem nos logs")
    void deveRetornar404ProblemDetailSemExporEmailNoDetailOuLogs(CapturedOutput output) throws Exception {
        String emailPesquisado = "naoexiste@empresa.com";
        when(service.buscarPorEmail(emailPesquisado))
                .thenThrow(new ClienteNaoEncontradoException("Cliente não encontrado para o e-mail informado"));

        String responseBody = mvc.perform(get("/api/v1/clientes/por-email").param("email", emailPesquisado))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").value("Cliente não encontrado para o e-mail informado"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(responseBody).doesNotContain(emailPesquisado);
        assertThat(output.getAll()).doesNotContain(emailPesquisado);
    }

    @Test
    @DisplayName("AC-4: Deve retornar 400 ProblemDetail quando o query param email estiver ausente, vazio ou em branco")
    void deveRetornar400ProblemDetailQuandoEmailAusenteOuEmBranco() throws Exception {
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

        mvc.perform(get("/api/v1/clientes/por-email").param("email", "  "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());

        verify(service, never()).buscarPorEmail(any());
    }

    @Test
    @DisplayName("AC-5: Deve retornar 400 ProblemDetail quando o query param email tiver formato inválido ou exceder 160 caracteres")
    void deveRetornar400ProblemDetailQuandoEmailFormatoInvalidoOuTamanhoExcedido() throws Exception {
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

        String emailMaiorQue160 = "a".repeat(60) + "@" + "b".repeat(60) + "." + "c".repeat(40) + ".com";
        mvc.perform(get("/api/v1/clientes/por-email").param("email", emailMaiorQue160))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty());

        verify(service, never()).buscarPorEmail(any());
    }

    @Test
    @DisplayName("AC-6: Deve retornar 200 OK com resumo consolidado total=5, ativos=3 e inativos=2")
    void deveRetornarResumoConsolidadoComRegistros() throws Exception {
        when(service.obterResumo()).thenReturn(new ClienteResumoResponse(5L, 3L, 2L));

        mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.ativos").value(3))
                .andExpect(jsonPath("$.inativos").value(2));

        verify(service).obterResumo();
    }

    @Test
    @DisplayName("AC-7: Deve retornar 200 OK com zeros em GET /resumo quando base estiver vazia")
    void deveRetornarResumoComZerosQuandoBaseVazia() throws Exception {
        when(service.obterResumo()).thenReturn(new ClienteResumoResponse(0L, 0L, 0L));

        mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.ativos").value(0))
                .andExpect(jsonPath("$.inativos").value(0));

        verify(service).obterResumo();
    }

    @Test
    @DisplayName("AC-8: Deve manter idempotência em chamadas repetidas e não regredir rotas vizinhas")
    void deveManterIdempotenciaENaoRegredirRotasExistentes() throws Exception {
        Instant criadoEm = Instant.parse("2026-01-15T10:30:00Z");
        ClienteResponse maria = new ClienteResponse(1L, "Maria Silva", "maria@empresa.com", true, criadoEm);
        when(service.buscarPorEmail("maria@empresa.com")).thenReturn(maria);
        when(service.obterResumo()).thenReturn(new ClienteResumoResponse(5L, 3L, 2L));
        when(service.contar(null)).thenReturn(new ClienteContagemResponse(5L));
        when(service.emailExiste("maria@empresa.com")).thenReturn(new ClienteEmailExisteResponse(true));
        when(service.listar(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(maria)));
        when(service.buscar(1L)).thenReturn(maria);

        String r1 = mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String r2 = mvc.perform(get("/api/v1/clientes/por-email").param("email", "maria@empresa.com"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(r1).isEqualTo(r2);

        String res1 = mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String res2 = mvc.perform(get("/api/v1/clientes/resumo"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(res1).isEqualTo(res2);

        mvc.perform(get("/api/v1/clientes/contagem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(5));
        mvc.perform(get("/api/v1/clientes/email-existe").param("email", "maria@empresa.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(true));
        mvc.perform(get("/api/v1/clientes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1L));
        mvc.perform(get("/api/v1/clientes/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L));

        verify(service, times(2)).buscarPorEmail("maria@empresa.com");
        verify(service, times(2)).obterResumo();
    }
}
