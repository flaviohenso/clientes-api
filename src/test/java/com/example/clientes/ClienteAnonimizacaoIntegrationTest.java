package com.example.clientes;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ClienteAnonimizacaoIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private MvcResult criarCliente(String nome, String email) throws Exception {
        return mvc.perform(post("/api/v1/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"%s\",\"email\":\"%s\"}".formatted(nome, email)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    @Test
    @DisplayName("Deve anonimizar cliente ativo persistindo alterações e preservando id e criadoEm (AC-1)")
    void deveAnonimizarClienteAtivoEPersistir() throws Exception {
        String criadoJson = criarCliente("Maria Silva", "maria.lgpd@empresa.com")
                .getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(criadoJson, "$.id")).longValue();
        String criadoEm = JsonPath.read(criadoJson, "$.criadoEm");
        String emailEsperado = "anonimizado-%d@anon.invalid".formatted(id);

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Solicitação do titular\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("Cliente Anonimizado"))
                .andExpect(jsonPath("$.email").value(emailEsperado))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm))
                .andExpect(jsonPath("$.anonimizadoEm").isNotEmpty());

        mvc.perform(get("/api/v1/clientes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("Cliente Anonimizado"))
                .andExpect(jsonPath("$.email").value(emailEsperado))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm));
    }

    @Test
    @DisplayName("Deve anonimizar cliente previamente inativo sem body preservando id e criadoEm (AC-2)")
    void deveAnonimizarClienteInativoSemBody() throws Exception {
        String criadoJson = criarCliente("João Souza", "joao.lgpd@empresa.com")
                .getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(criadoJson, "$.id")).longValue();
        String criadoEm = JsonPath.read(criadoJson, "$.criadoEm");
        String emailEsperado = "anonimizado-%d@anon.invalid".formatted(id);

        mvc.perform(delete("/api/v1/clientes/{id}", id))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("Cliente Anonimizado"))
                .andExpect(jsonPath("$.email").value(emailEsperado))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm))
                .andExpect(jsonPath("$.anonimizadoEm").isNotEmpty());
    }

    @Test
    @DisplayName("Deve retornar 409 Conflict ao tentar re-anonimizar cliente já anonimizado (AC-3)")
    void deveRetornar409EmReAnonimizacao() throws Exception {
        String criadoJson = criarCliente("Carlos Lima", "carlos.lgpd@empresa.com")
                .getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(criadoJson, "$.id")).longValue();

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(content().string(not(containsString("Carlos Lima"))))
                .andExpect(content().string(not(containsString("carlos.lgpd@empresa.com"))));
    }

    @Test
    @DisplayName("Deve retornar 409 Conflict em PUT posterior e preservar dados anonimizados (AC-4)")
    void deveRetornar409EmPutPosteriorEPreservarDadosAnonimizados() throws Exception {
        String criadoJson = criarCliente("Ana Paula", "ana.lgpd@empresa.com")
                .getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(criadoJson, "$.id")).longValue();
        String criadoEm = JsonPath.read(criadoJson, "$.criadoEm");
        String emailEsperado = "anonimizado-%d@anon.invalid".formatted(id);

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id))
                .andExpect(status().isOk());

        mvc.perform(put("/api/v1/clientes/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Tentativa Edicao\",\"email\":\"tentativa@empresa.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(get("/api/v1/clientes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Cliente Anonimizado"))
                .andExpect(jsonPath("$.email").value(emailEsperado))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm));
    }

    @Test
    @DisplayName("Deve retornar 404 Not Found ao anonimizar id inexistente (AC-5)")
    void deveRetornar404ParaIdInexistente() throws Exception {
        mvc.perform(post("/api/v1/clientes/99999/anonimizar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Deve retornar 400 Bad Request para motivo com 201 caracteres sem anonimizar nem vazar motivo (AC-6)")
    void deveRetornar400ParaMotivoAcimaDe200Caracteres() throws Exception {
        String criadoJson = criarCliente("Beatriz Rocha", "beatriz.lgpd@empresa.com")
                .getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(criadoJson, "$.id")).longValue();
        String motivoLongo = "MOTIVO-CONFIDENCIAL-" + "a".repeat(181);

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"%s\"}".formatted(motivoLongo)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(content().string(not(containsString("MOTIVO-CONFIDENCIAL-"))));

        mvc.perform(get("/api/v1/clientes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Beatriz Rocha"))
                .andExpect(jsonPath("$.email").value("beatriz.lgpd@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(true));
    }
}
