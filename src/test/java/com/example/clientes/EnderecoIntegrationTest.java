package com.example.clientes;

import com.example.clientes.repository.ClienteRepository;
import com.example.clientes.repository.EnderecoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class EnderecoIntegrationTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    EnderecoRepository enderecoRepository;

    @Autowired
    ClienteRepository clienteRepository;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        enderecoRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        enderecoRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    private Long criarCliente(String nome, String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"%s\",\"email\":\"%s\"}".formatted(nome, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private String payloadEndereco(String cep, String logradouro, String numero, String uf, boolean principal) {
        return """
                {
                  "cep": "%s",
                  "logradouro": "%s",
                  "numero": "%s",
                  "complemento": "Lado ímpar",
                  "bairro": "Centro",
                  "cidade": "São Paulo",
                  "uf": "%s",
                  "principal": %s
                }
                """.formatted(cep, logradouro, numero, uf, principal);
    }

    private Long criarEndereco(Long clienteId, String cep, String logradouro, String uf, boolean principal) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco(cep, logradouro, "100", uf, principal)))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    @DisplayName("AC-1 e AC-2: Primeiro endereço vira principal com normalização; segundo principal desmarca anterior")
    void fluxoCriacaoENormalizacaoEPrincipalUnico() throws Exception {
        Long clienteId = criarCliente("Ana", "ana@exemplo.com");

        MvcResult firstResult = mvc.perform(post("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco("01001-000", "Praça da Sé", "100", "sp", false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteId").value(clienteId))
                .andExpect(jsonPath("$.cep").value("01001000"))
                .andExpect(jsonPath("$.uf").value("SP"))
                .andExpect(jsonPath("$.principal").value(true))
                .andReturn();

        Long e1 = ((Number) JsonPath.read(firstResult.getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(post("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco("20040-020", "Av Rio Branco", "200", "rj", true)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/v1/clientes/" + clienteId + "/enderecos/" + (e1 + 1))))
                .andExpect(jsonPath("$.uf").value("RJ"))
                .andExpect(jsonPath("$.principal").value(true));

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(e1))
                .andExpect(jsonPath("$.content[0].principal").value(false))
                .andExpect(jsonPath("$.content[1].principal").value(true));
    }

    @Test
    @DisplayName("AC-3: Definir endereço principal via PATCH é atômico e idempotente")
    void definirPrincipalIdempotente() throws Exception {
        Long clienteId = criarCliente("Bruno", "bruno@exemplo.com");
        Long e1 = criarEndereco(clienteId, "01001-000", "Rua A", "sp", true);
        Long e2 = criarEndereco(clienteId, "01002-000", "Rua B", "sp", false);

        mvc.perform(patch("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}/principal", clienteId, e2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(e2))
                .andExpect(jsonPath("$.principal").value(true));

        mvc.perform(patch("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}/principal", clienteId, e2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(e2))
                .andExpect(jsonPath("$.principal").value(true));

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(e1))
                .andExpect(jsonPath("$.content[0].principal").value(false))
                .andExpect(jsonPath("$.content[1].id").value(e2))
                .andExpect(jsonPath("$.content[1].principal").value(true));
    }

    @Test
    @DisplayName("AC-4: Cliente inativo bloqueia POST e PATCH com 409, mas permite GET e DELETE")
    void clienteInativoBloqueiaMutacoesEPermiteGetEDelete() throws Exception {
        Long clienteId = criarCliente("Carlos", "carlos@exemplo.com");
        Long e1 = criarEndereco(clienteId, "01001-000", "Rua A", "sp", true);

        mvc.perform(delete("/api/v1/clientes/{id}", clienteId))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco("01002-000", "Rua B", "200", "sp", false)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(patch("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}/principal", clienteId, e1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mvc.perform(delete("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}", clienteId, e1))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("AC-5: Limite máximo de 10 endereços por cliente retorna 409 no 11º")
    void limiteDeDezEnderecosRetorna409() throws Exception {
        Long clienteId = criarCliente("Daniela", "daniela@exemplo.com");

        for (int i = 1; i <= 10; i++) {
            criarEndereco(clienteId, "01001-000", "Rua " + i, "sp", false);
        }

        mvc.perform(post("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco("01001-000", "Rua 11", "11", "sp", false)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("AC-6: Proteção BOLA/IDOR retorna 404 sem alterar ou excluir endereço de outro cliente")
    void protecaoBolaIdorRetorna404SemAlterarDados() throws Exception {
        Long clienteA = criarCliente("Eduardo", "eduardo@exemplo.com");
        Long clienteB = criarCliente("Fernanda", "fernanda@exemplo.com");
        Long enderecoA = criarEndereco(clienteA, "01001-000", "Rua A", "sp", true);

        mvc.perform(patch("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}/principal", clienteB, enderecoA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(delete("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}", clienteB, enderecoA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(enderecoA));
    }

    @Test
    @DisplayName("AC-7 e AC-8: Remover principal promove maior ID remanescente e remover último deixa lista vazia")
    void remocaoPromoveMaiorIdEDeixaVazioAoRemoverUltimo() throws Exception {
        Long clienteId = criarCliente("Gabriel", "gabriel@exemplo.com");
        Long e1 = criarEndereco(clienteId, "01001-000", "Rua 1", "sp", true);
        Long e2 = criarEndereco(clienteId, "01002-000", "Rua 2", "sp", false);
        Long e3 = criarEndereco(clienteId, "01003-000", "Rua 3", "sp", false);

        mvc.perform(delete("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}", clienteId, e1))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(e2))
                .andExpect(jsonPath("$.content[0].principal").value(false))
                .andExpect(jsonPath("$.content[1].id").value(e3))
                .andExpect(jsonPath("$.content[1].principal").value(true));

        mvc.perform(delete("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}", clienteId, e2))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/clientes/{clienteId}/enderecos/{enderecoId}", clienteId, e3))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("AC-9: Filtro por UF case-insensitive, clamp de size em 50 e erro 400 para UF inválida")
    void listagemComFiltroUfClampSizeEErroUfInvalida() throws Exception {
        Long clienteId = criarCliente("Helena", "helena@exemplo.com");
        criarEndereco(clienteId, "01001-000", "Rua SP", "sp", true);
        criarEndereco(clienteId, "20040-020", "Rua RJ", "rj", false);

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .param("uf", "sp")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].uf").value("SP"));

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));

        mvc.perform(get("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .param("uf", "XX"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("AC-10: Validação de entrada retorna 400 e cliente inexistente retorna 404 nos 4 endpoints")
    void validacaoEntradaEClienteInexistenteNosQuatroEndpoints() throws Exception {
        Long clienteId = criarCliente("Igor", "igor@exemplo.com");

        mvc.perform(post("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco("123", "Rua A", "10", "sp", false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mvc.perform(post("/api/v1/clientes/{clienteId}/enderecos", clienteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco("01001-000", "Rua A", "10", "XX", false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mvc.perform(post("/api/v1/clientes/99999/enderecos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadEndereco("01001-000", "Rua A", "10", "sp", false)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(get("/api/v1/clientes/99999/enderecos"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(patch("/api/v1/clientes/99999/enderecos/1/principal"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mvc.perform(delete("/api/v1/clientes/99999/enderecos/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
