package com.example.clientes.controller;

import com.example.clientes.domain.Cliente;
import com.example.clientes.dto.ClienteResponse;
import com.example.clientes.dto.ClienteStatusRequest;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.exception.GlobalExceptionHandler;
import com.example.clientes.repository.ClienteRepository;
import com.example.clientes.service.ClienteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ClienteControllerPorDominioEStatusTest {

    @Nested
    @WebMvcTest(ClienteController.class)
    @Import(GlobalExceptionHandler.class)
    class ControllerSliceTest {

        @Autowired
        private MockMvc mvc;

        @MockitoBean
        private ClienteService service;

        @Test
        @DisplayName("AC-1 / AC-2: Deve normalizar domínio (trim, lowercase e remoção de '@' inicial) antes de delegar ao service")
        void deveNormalizarDominioEDelegarAoService() throws Exception {
            ClienteResponse ana = new ClienteResponse(1L, "Ana", "ana@empresa.com", true, Instant.now());
            when(service.listarPorDominio(eq("empresa.com"), eq(true), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(ana), PageRequest.of(0, 20), 1));

            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", " @Empresa.com ")
                            .param("ativo", "true"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].email").value("ana@empresa.com"))
                    .andExpect(jsonPath("$.totalElements").value(1));

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(service).listarPorDominio(eq("empresa.com"), eq(true), pageableCaptor.capture());
            assertEquals(20, pageableCaptor.getValue().getPageSize());
        }

        @Test
        @DisplayName("AC-5: Deve retornar HTTP 400 ProblemDetail quando parâmetro dominio estiver ausente")
        void deveRetornar400QuandoDominioAusente() throws Exception {
            mvc.perform(get("/api/v1/clientes/por-dominio"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").isNotEmpty());

            verify(service, never()).listarPorDominio(any(), any(), any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "@", "@@empresa.com", "@ empresa.com", "semponto", "emp%resa.com", "*empresa.com", "empresa.c"})
        @DisplayName("AC-5: Deve rejeitar domínios vazios, com múltiplos '@' ou inválidos com HTTP 400 ProblemDetail")
        void deveRetornar400QuandoDominioInvalido(String dominioInvalido) throws Exception {
            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", dominioInvalido))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").isNotEmpty());

            verify(service, never()).listarPorDominio(any(), any(), any());
        }

        @Test
        @DisplayName("Deve retornar HTTP 400 ProblemDetail quando parâmetro booleano ativo for inválido")
        void deveRetornar400QuandoAtivoBooleanoInvalido() throws Exception {
            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", "empresa.com")
                            .param("ativo", "invalido"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));

            verify(service, never()).listarPorDominio(any(), any(), any());
        }

        @Test
        @DisplayName("AC-7 / AC-9: Deve delegar PATCH /{id}/status ao service e retornar HTTP 200 OK com ClienteResponse")
        void deveAlterarStatusComSucesso() throws Exception {
            ClienteResponse atualizado = new ClienteResponse(1L, "Ana", "ana@empresa.com", false, Instant.now());
            when(service.alterarStatus(eq(1L), eq(new ClienteStatusRequest(false)))).thenReturn(atualizado);

            mvc.perform(patch("/api/v1/clientes/{id}/status", 1L)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": false}"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.ativo").value(false));
        }

        @Test
        @DisplayName("AC-10: Deve retornar HTTP 404 ProblemDetail quando cliente não existir em PATCH /{id}/status")
        void deveRetornar404QuandoClienteNaoExistirNoStatus() throws Exception {
            when(service.alterarStatus(eq(999L), eq(new ClienteStatusRequest(true))))
                    .thenThrow(new ClienteNaoEncontradoException(999L));

            mvc.perform(patch("/api/v1/clientes/{id}/status", 999L)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": true}"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.title").isNotEmpty());
        }

        @Test
        @DisplayName("AC-11: Deve retornar HTTP 400 ProblemDetail para corpo ausente, malformado ou ativo nulo em PATCH /{id}/status")
        void deveRetornar400ParaCorpoAusenteMalformadoOuAtivoNulo() throws Exception {
            mvc.perform(patch("/api/v1/clientes/{id}/status", 1L)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));

            mvc.perform(patch("/api/v1/clientes/{id}/status", 1L)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));

            mvc.perform(patch("/api/v1/clientes/{id}/status", 1L)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": null}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));

            mvc.perform(patch("/api/v1/clientes/{id}/status", 1L)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": "))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));

            mvc.perform(patch("/api/v1/clientes/{id}/status", "abc")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": true}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));

            verify(service, never()).alterarStatus(any(), any());
        }
    }

    @Nested
    @SpringBootTest
    @AutoConfigureMockMvc
    class EndToEndIntegrationTest {

        @Autowired
        private MockMvc mvc;

        @Autowired
        private ClienteRepository repository;

        @BeforeEach
        void setUp() {
            repository.deleteAll();
        }

        @Test
        @DisplayName("AC-1, AC-2, AC-3 e AC-4: Deve listar por domínio exato com normalização e filtro opcional de ativo")
        void deveListarPorDominioExatoComFiltrosENormalizacao() throws Exception {
            Cliente ana = repository.save(new Cliente("Ana", "ana@empresa.com"));
            Cliente bruno = new Cliente("Bruno", "bruno@empresa.com");
            bruno.inativar();
            repository.save(bruno);
            repository.save(new Cliente("Carlos", "carlos@outraempresa.com"));

            // AC-1: sem filtro ativo, case-insensitive, sem casar sufixo parcial outraempresa.com
            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", "EMPRESA.COM"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(2))
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.content[*].email", containsInAnyOrder("ana@empresa.com", "bruno@empresa.com")));

            // AC-2: com espaços, '@' inicial e ativo=true
            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", " @Empresa.com ")
                            .param("ativo", "true"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].id").value(ana.getId()))
                    .andExpect(jsonPath("$.content[0].email").value("ana@empresa.com"))
                    .andExpect(jsonPath("$.content[0].ativo").value(true));

            // AC-3: ativo=false
            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", "empresa.com")
                            .param("ativo", "false"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].email").value("bruno@empresa.com"))
                    .andExpect(jsonPath("$.content[0].ativo").value(false));

            // AC-4: domínio inexistente retorna página vazia
            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", "inexistente.org"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.content", hasSize(0)));
        }

        @Test
        @DisplayName("AC-6: Deve limitar o tamanho da página em no máximo 100 registros quando size > 100")
        void deveLimitarTamanhoPaginaEm100() throws Exception {
            repository.save(new Cliente("Ana", "ana@empresa.com"));

            mvc.perform(get("/api/v1/clientes/por-dominio")
                            .param("dominio", "empresa.com")
                            .param("page", "0")
                            .param("size", "150"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(100))
                    .andExpect(jsonPath("$.totalElements").value(1));
        }

        @Test
        @DisplayName("AC-7, AC-8, AC-9 e Não Regressão: Deve alterar status idempotentemente e manter compatibilidade com endpoints existentes")
        void deveAlterarStatusIdempotentementeESemRegressaoEmEndpointsExistentes() throws Exception {
            Cliente cliente = repository.save(new Cliente("Ana", "ana@empresa.com"));
            Cliente outro = repository.save(new Cliente("Outro", "outro@empresa.com"));

            // AC-7: inativar via PATCH /{id}/status
            mvc.perform(patch("/api/v1/clientes/{id}/status", cliente.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(cliente.getId()))
                    .andExpect(jsonPath("$.ativo").value(false));
            assertFalse(repository.findById(cliente.getId()).orElseThrow().isAtivo());

            // AC-8: repetir inativação de forma idempotente
            mvc.perform(patch("/api/v1/clientes/{id}/status", cliente.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(cliente.getId()))
                    .andExpect(jsonPath("$.ativo").value(false));
            assertFalse(repository.findById(cliente.getId()).orElseThrow().isAtivo());

            // AC-9: reativar via PATCH /{id}/status
            mvc.perform(patch("/api/v1/clientes/{id}/status", cliente.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ativo\": true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(cliente.getId()))
                    .andExpect(jsonPath("$.ativo").value(true));
            assertTrue(repository.findById(cliente.getId()).orElseThrow().isAtivo());

            // Não regressão: DELETE /{id}, PATCH /{id}/reativar e PATCH /inativar-lote
            mvc.perform(delete("/api/v1/clientes/{id}", cliente.getId()))
                    .andExpect(status().isNoContent());
            assertFalse(repository.findById(cliente.getId()).orElseThrow().isAtivo());

            mvc.perform(patch("/api/v1/clientes/{id}/reativar", cliente.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ativo").value(true));
            assertTrue(repository.findById(cliente.getId()).orElseThrow().isAtivo());

            mvc.perform(patch("/api/v1/clientes/inativar-lote")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"ids\": [" + cliente.getId() + ", " + outro.getId() + "]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProcessados").value(2));
            assertFalse(repository.findById(cliente.getId()).orElseThrow().isAtivo());
            assertFalse(repository.findById(outro.getId()).orElseThrow().isAtivo());
        }
    }
}
