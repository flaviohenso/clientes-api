package com.example.clientes;

import com.example.clientes.domain.Cliente;
import com.example.clientes.repository.ClienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ClientePorDominioEStatusQaIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ClienteRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("SC-5 e Borda: Deve listar por subdomínio composto com hífen e ignorar local-part contendo o domínio ou subdomínio distinto")
    void deveListarPorSubdominioCompostoComHifenESemFalsoPositivoNoLocalPart() throws Exception {
        repository.save(new Cliente("Diretoria", "diretoria@corp.empresa-br.com.br"));
        repository.save(new Cliente("Contato", "contato@empresa-br.com.br"));
        repository.save(new Cliente("Falso Local", "corp.empresa-br.com.br@outro.org"));

        mvc.perform(get("/api/v1/clientes/por-dominio")
                        .param("dominio", "@corp.empresa-br.com.br")
                        .param("ativo", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].email").value("diretoria@corp.empresa-br.com.br"));

        mvc.perform(get("/api/v1/clientes/por-dominio")
                        .param("dominio", "empresa-br.com.br"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("contato@empresa-br.com.br"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"emp%resa.com", "emp_resa.com", "*empresa.com", "empresa.com' OR '1'='1"})
    @DisplayName("SC-9: Deve bloquear curingas SQL/glob e tentativas de injeção no parâmetro dominio com HTTP 400 ProblemDetail")
    void deveBloquearCuringasETentativasDeInjecaoNoDominio(String dominioMalicioso) throws Exception {
        repository.save(new Cliente("Ana", "ana@empresa.com"));

        mvc.perform(get("/api/v1/clientes/por-dominio")
                        .param("dominio", dominioMalicioso))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("SC-11: Deve limitar efetivamente content em 100 itens quando existirem 120 clientes e size=150")
    void deveLimitarRetornoEm100ItensQuandoHouver120Registros() throws Exception {
        List<Cliente> lote = new ArrayList<>(120);
        for (int i = 1; i <= 120; i++) {
            lote.add(new Cliente("Cliente %03d".formatted(i), "cliente%03d@empresa.com".formatted(i)));
        }
        repository.saveAll(lote);

        mvc.perform(get("/api/v1/clientes/por-dominio")
                        .param("dominio", "empresa.com")
                        .param("page", "0")
                        .param("size", "150"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.content", hasSize(100)))
                .andExpect(jsonPath("$.totalElements").value(120))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    @DisplayName("SC-12 e Borda: Deve aplicar paginação padrão (page=0, size=20), ordenação customizada e página além do total")
    void deveAplicarPaginacaoPadraoEOrdenacaoCustomizada() throws Exception {
        repository.save(new Cliente("Zeca", "zeca@Empresa.COM"));
        repository.save(new Cliente("Amanda", "amanda@empresa.com"));

        mvc.perform(get("/api/v1/clientes/por-dominio")
                        .param("dominio", "empresa.com")
                        .param("sort", "nome,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].nome").value("Amanda"))
                .andExpect(jsonPath("$.content[1].nome").value("Zeca"));

        mvc.perform(get("/api/v1/clientes/por-dominio")
                        .param("dominio", "empresa.com")
                        .param("page", "5")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("SC-15: Deve ativar cliente inativo e manter ativo=true de forma idempotente em chamadas repetidas")
    void deveGarantirIdempotenciaParaAtivoTrueRepetido() throws Exception {
        Cliente cliente = new Cliente("Bruno", "bruno@empresa.com");
        cliente.inativar();
        cliente = repository.save(cliente);

        mvc.perform(patch("/api/v1/clientes/{id}/status", cliente.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cliente.getId()))
                .andExpect(jsonPath("$.ativo").value(true));

        mvc.perform(patch("/api/v1/clientes/{id}/status", cliente.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cliente.getId()))
                .andExpect(jsonPath("$.ativo").value(true));

        assertTrue(repository.findById(cliente.getId()).orElseThrow().isAtivo());
    }

    @Test
    @DisplayName("SC-18: Deve rejeitar tipo inválido booleano (string 'sim') no campo ativo com HTTP 400 ProblemDetail")
    void deveRejeitarTipoInvalidoNoCampoAtivo() throws Exception {
        Cliente cliente = repository.save(new Cliente("Ana", "ana@empresa.com"));

        mvc.perform(patch("/api/v1/clientes/{id}/status", cliente.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\": \"sim\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }
}
