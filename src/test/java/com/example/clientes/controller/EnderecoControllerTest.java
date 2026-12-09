package com.example.clientes.controller;

import com.example.clientes.dto.EnderecoRequest;
import com.example.clientes.dto.EnderecoResponse;
import com.example.clientes.exception.ClienteInativoException;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.exception.EnderecoNaoEncontradoException;
import com.example.clientes.exception.LimiteEnderecosExcedidoException;
import com.example.clientes.service.EnderecoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EnderecoController.class)
class EnderecoControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    EnderecoService service;

    private static final String PAYLOAD_VALIDO = """
            {
              "cep": "01001-000",
              "logradouro": "Praça da Sé",
              "numero": "100",
              "complemento": "Lado ímpar",
              "bairro": "Sé",
              "cidade": "São Paulo",
              "uf": "sp",
              "principal": false
            }
            """;

    private static EnderecoResponse enderecoResponse(Long id, Long clienteId, boolean principal) {
        return new EnderecoResponse(
                id,
                clienteId,
                "01001000",
                "Praça da Sé",
                "100",
                "Lado ímpar",
                "Sé",
                "São Paulo",
                "SP",
                principal
        );
    }

    @Test
    @DisplayName("Deve cadastrar endereço e retornar 201 Created com header Location (AC-1)")
    void criarEnderecoRetorna201ComLocation() throws Exception {
        when(service.criar(eq(10L), any(EnderecoRequest.class)))
                .thenReturn(enderecoResponse(1L, 10L, true));

        mvc.perform(post("/api/v1/clientes/10/enderecos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/clientes/10/enderecos/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.clienteId").value(10))
                .andExpect(jsonPath("$.cep").value("01001000"))
                .andExpect(jsonPath("$.uf").value("SP"))
                .andExpect(jsonPath("$.principal").value(true));
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request para payload inválido no POST (AC-10)")
    void criarEnderecoPayloadInvalidoRetorna400() throws Exception {
        String payloadInvalido = """
                {
                  "cep": "",
                  "logradouro": "",
                  "numero": "",
                  "bairro": "",
                  "cidade": "",
                  "uf": ""
                }
                """;

        mvc.perform(post("/api/v1/clientes/10/enderecos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("Deve retornar 404 ProblemDetail ao cadastrar endereço para cliente inexistente (AC-10)")
    void criarEnderecoClienteInexistenteRetorna404() throws Exception {
        when(service.criar(eq(999L), any(EnderecoRequest.class)))
                .thenThrow(new ClienteNaoEncontradoException(999L));

        mvc.perform(post("/api/v1/clientes/999/enderecos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Deve retornar 409 ProblemDetail ao cadastrar endereço para cliente inativo (AC-4)")
    void criarEnderecoClienteInativoRetorna409() throws Exception {
        when(service.criar(eq(20L), any(EnderecoRequest.class)))
                .thenThrow(new ClienteInativoException(20L));

        mvc.perform(post("/api/v1/clientes/20/enderecos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Deve retornar 409 ProblemDetail quando limite de 10 endereços for atingido (AC-5)")
    void criarEnderecoLimiteExcedidoRetorna409() throws Exception {
        when(service.criar(eq(10L), any(EnderecoRequest.class)))
                .thenThrow(new LimiteEnderecosExcedidoException("Limite atingido"));

        mvc.perform(post("/api/v1/clientes/10/enderecos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Deve listar endereços paginados sem filtro retornando 200 OK (AC-9)")
    void listarEnderecosSemFiltroRetorna200() throws Exception {
        when(service.listar(eq(10L), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(enderecoResponse(1L, 10L, true)), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/v1/clientes/10/enderecos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].uf").value("SP"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("Deve listar endereços filtrando por UF retornando 200 OK (AC-9)")
    void listarEnderecosComFiltroUfRetorna200() throws Exception {
        when(service.listar(eq(10L), eq("sp"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(enderecoResponse(1L, 10L, true)), PageRequest.of(0, 10), 1));

        mvc.perform(get("/api/v1/clientes/10/enderecos")
                        .param("uf", "sp")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].uf").value("SP"));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail quando UF informada no GET for inválida (AC-9)")
    void listarEnderecosComUfInvalidaRetorna400() throws Exception {
        when(service.listar(eq(10L), eq("XX"), any(Pageable.class)))
                .thenThrow(new IllegalArgumentException("UF inválida: XX"));

        mvc.perform(get("/api/v1/clientes/10/enderecos").param("uf", "XX"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Deve definir endereço principal retornando 200 OK (AC-3)")
    void definirPrincipalRetorna200() throws Exception {
        when(service.definirPrincipal(10L, 2L)).thenReturn(enderecoResponse(2L, 10L, true));

        mvc.perform(patch("/api/v1/clientes/10/enderecos/2/principal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.principal").value(true));
    }

    @Test
    @DisplayName("Deve retornar 404 ProblemDetail ao definir principal de endereço não encontrado ou de outro cliente (AC-6)")
    void definirPrincipalNaoEncontradoRetorna404() throws Exception {
        when(service.definirPrincipal(20L, 1L)).thenThrow(new EnderecoNaoEncontradoException(1L));

        mvc.perform(patch("/api/v1/clientes/20/enderecos/1/principal"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Deve retornar 409 ProblemDetail ao definir principal para cliente inativo (AC-4)")
    void definirPrincipalClienteInativoRetorna409() throws Exception {
        when(service.definirPrincipal(20L, 1L)).thenThrow(new ClienteInativoException(20L));

        mvc.perform(patch("/api/v1/clientes/20/enderecos/1/principal"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Deve remover endereço retornando 204 No Content (AC-7 / AC-8)")
    void removerEnderecoRetorna204() throws Exception {
        doNothing().when(service).remover(10L, 1L);

        mvc.perform(delete("/api/v1/clientes/10/enderecos/1"))
                .andExpect(status().isNoContent());

        verify(service).remover(10L, 1L);
    }

    @Test
    @DisplayName("Deve retornar 404 ProblemDetail ao remover endereço inexistente ou de outro cliente (AC-6)")
    void removerEnderecoNaoEncontradoRetorna404() throws Exception {
        doThrow(new EnderecoNaoEncontradoException(1L)).when(service).remover(20L, 1L);

        mvc.perform(delete("/api/v1/clientes/20/enderecos/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
