package com.example.clientes.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ClienteNomeRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDownValidator() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    @Test
    @DisplayName("Deve rejeitar nome nulo")
    void deveRejeitarNomeNulo() {
        ClienteNomeRequest request = new ClienteNomeRequest(null);

        assertThat(request.nome()).isNull();
        assertSingleViolation(request, NotBlank.class);
    }

    @Test
    @DisplayName("Deve rejeitar nome vazio")
    void deveRejeitarNomeVazio() {
        ClienteNomeRequest request = new ClienteNomeRequest("");

        assertThat(request.nome()).isEmpty();
        assertBlankViolation(request);
    }

    @Test
    @DisplayName("Deve rejeitar nome composto apenas por espaços após normalização")
    void deveRejeitarNomeComApenasEspacos() {
        ClienteNomeRequest request = new ClienteNomeRequest("   ");

        assertThat(request.nome()).isEmpty();
        assertBlankViolation(request);
    }

    @Test
    @DisplayName("Deve rejeitar nome com apenas 1 caractere útil")
    void deveRejeitarNomeComUmCaractereUtil() {
        ClienteNomeRequest request = new ClienteNomeRequest("A");

        assertThat(request.nome()).isEqualTo("A");
        assertSingleViolation(request, Size.class);
    }

    @Test
    @DisplayName("Deve rejeitar nome com 1 caractere útil cercado por espaços nas extremidades")
    void deveRejeitarNomeComUmCaractereUtilComEspacos() {
        ClienteNomeRequest request = new ClienteNomeRequest("  A  ");

        assertThat(request.nome()).isEqualTo("A");
        assertSingleViolation(request, Size.class);
    }

    @Test
    @DisplayName("Deve aceitar nome no limite mínimo de 2 caracteres úteis")
    void deveAceitarNomeComDoisCaracteresUteis() {
        ClienteNomeRequest request = new ClienteNomeRequest("Li");

        assertThat(request.nome()).isEqualTo("Li");
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("Deve aceitar nome no limite mínimo de 2 caracteres úteis após remoção de espaços")
    void deveAceitarNomeComDoisCaracteresUteisComEspacos() {
        ClienteNomeRequest request = new ClienteNomeRequest("  Li  ");

        assertThat(request.nome()).isEqualTo("Li");
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("Deve aceitar nome no limite máximo de 120 caracteres úteis")
    void deveAceitarNomeComCentoEVinteCaracteresUteis() {
        String nome120 = "A".repeat(120);
        ClienteNomeRequest request = new ClienteNomeRequest(nome120);

        assertThat(request.nome()).hasSize(120).isEqualTo(nome120);
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("Deve aceitar nome com 120 caracteres úteis após remoção de espaços nas extremidades")
    void deveAceitarNomeComCentoEVinteCaracteresUteisComEspacos() {
        String nome120 = "A".repeat(120);
        ClienteNomeRequest request = new ClienteNomeRequest("  " + nome120 + "  ");

        assertThat(request.nome()).hasSize(120).isEqualTo(nome120);
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("Deve rejeitar nome com 121 caracteres úteis")
    void deveRejeitarNomeComCentoEVinteEUmCaracteres() {
        String nome121 = "A".repeat(121);
        ClienteNomeRequest request = new ClienteNomeRequest(nome121);

        assertThat(request.nome()).hasSize(121);
        assertSingleViolation(request, Size.class);
    }

    @Test
    @DisplayName("Deve remover espaços das extremidades preservando espaços internos")
    void deveRemoverEspacosDasExtremidadesEPreservarEspacosInternos() {
        ClienteNomeRequest request = new ClienteNomeRequest("  Maria   Silva  ");

        assertThat(request.nome()).isEqualTo("Maria   Silva");
        assertThat(validator.validate(request)).isEmpty();
    }

    private void assertSingleViolation(ClienteNomeRequest request, Class<?> expectedAnnotation) {
        Set<ConstraintViolation<ClienteNomeRequest>> violations = validator.validate(request);
        assertThat(violations)
                .hasSize(1)
                .allSatisfy(violation -> {
                    assertThat(violation.getPropertyPath().toString()).isEqualTo("nome");
                    assertThat(violation.getConstraintDescriptor().getAnnotation()).isInstanceOf(expectedAnnotation);
                });
    }

    private void assertBlankViolation(ClienteNomeRequest request) {
        Set<ConstraintViolation<ClienteNomeRequest>> violations = validator.validate(request);
        assertThat(violations)
                .isNotEmpty()
                .allSatisfy(violation -> assertThat(violation.getPropertyPath().toString()).isEqualTo("nome"))
                .anySatisfy(violation ->
                        assertThat(violation.getConstraintDescriptor().getAnnotation()).isInstanceOf(NotBlank.class));
    }
}
