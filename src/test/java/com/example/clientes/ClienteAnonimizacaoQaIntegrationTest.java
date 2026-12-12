package com.example.clientes;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ClienteAnonimizacaoQaIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private Long criarCliente(String nome, String email) throws Exception {
        String json = mvc.perform(post("/api/v1/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"%s\",\"email\":\"%s\"}".formatted(nome, email)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    @Test
    @DisplayName("Deve anonimizar cliente com variações vazias e nulas do corpo opcional (SC-8)")
    void deveAnonimizarComVariacoesVaziasENulasDoCorpo() throws Exception {
        Long idVazio = criarCliente("Cliente Um", "um.qa@empresa.com");
        Long idNulo = criarCliente("Cliente Dois", "dois.qa@empresa.com");
        Long idStringVazia = criarCliente("Cliente Tres", "tres.qa@empresa.com");

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", idVazio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Cliente Anonimizado"))
                .andExpect(jsonPath("$.email").value("anonimizado-%d@anon.invalid".formatted(idVazio)))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.anonimizadoEm").isNotEmpty());

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", idNulo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("anonimizado-%d@anon.invalid".formatted(idNulo)))
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", idStringVazia)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("anonimizado-%d@anon.invalid".formatted(idStringVazia)))
                .andExpect(jsonPath("$.ativo").value(false));
    }

    @Test
    @DisplayName("Deve anonimizar cliente com motivo exatamente no limite de 200 caracteres (SC-9)")
    void deveAnonimizarComMotivoNoLimiteDe200Caracteres() throws Exception {
        Long id = criarCliente("Cliente Limite", "limite.qa@empresa.com");
        String motivo200 = "m".repeat(200);

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"%s\"}".formatted(motivo200)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("Cliente Anonimizado"))
                .andExpect(jsonPath("$.email").value("anonimizado-%d@anon.invalid".formatted(id)))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.anonimizadoEm").isNotEmpty())
                .andExpect(jsonPath("$.motivo").doesNotExist());
    }

    @Test
    @DisplayName("Deve manter PUT funcional para cliente inativo não anonimizado (SC-11)")
    void devePermitirPutParaClienteInativoNaoAnonimizado() throws Exception {
        Long id = criarCliente("Carlos Lima", "carlos.qa@empresa.com");

        mvc.perform(delete("/api/v1/clientes/{id}", id))
                .andExpect(status().isNoContent());

        mvc.perform(put("/api/v1/clientes/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Carlos Atualizado\",\"email\":\"carlos.novo.qa@empresa.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("Carlos Atualizado"))
                .andExpect(jsonPath("$.email").value("carlos.novo.qa@empresa.com"))
                .andExpect(jsonPath("$.ativo").value(false));
    }

    @Test
    @DisplayName("Não deve vazar PII, motivo sensível ou stacktrace em erro 400 (SC-13)")
    void naoDeveVazarPiiMotivoOuStacktraceEmErro400() throws Exception {
        Long id = criarCliente("Maria Sigilo", "maria.sigilo@empresa.com");
        String motivoSensivel = "CPF 123.456.789-00 maria.sigilo@empresa.com <script>alert(1)</script> " + "x".repeat(140);

        mvc.perform(post("/api/v1/clientes/{id}/anonimizar", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"%s\"}".formatted(motivoSensivel)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(content().string(not(containsString("123.456.789-00"))))
                .andExpect(content().string(not(containsString("Maria Sigilo"))))
                .andExpect(content().string(not(containsString("maria.sigilo@empresa.com"))))
                .andExpect(content().string(not(containsString("<script>"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    @DisplayName("Deve retornar 400 ProblemDetail para ID malformado no path de anonimização (SC-14)")
    void deveRetornar400ParaIdMalformadoNoPath() throws Exception {
        mvc.perform(post("/api/v1/clientes/abc/anonimizar"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(content().string(not(containsString("MethodArgumentTypeMismatchException"))));
    }
}
