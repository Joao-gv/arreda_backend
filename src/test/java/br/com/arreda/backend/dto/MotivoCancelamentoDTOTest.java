package br.com.arreda.backend.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MotivoCancelamentoDTOTest {

    private static Validator validator;
    private static jakarta.validation.ValidatorFactory validatorFactory;

    @BeforeAll
    static void criarValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void fecharValidator() {
        validatorFactory.close();
    }

    @Test
    void motivoEmBrancoEInvalido() {
        assertFalse(validator.validate(new MotivoCancelamentoDTO("  ")).isEmpty());
    }

    @Test
    void motivoComAteMilCaracteresEValido() {
        assertTrue(validator.validate(new MotivoCancelamentoDTO("x".repeat(1000))).isEmpty());
    }

    @Test
    void motivoMaiorQueMilCaracteresEInvalido() {
        assertFalse(validator.validate(new MotivoCancelamentoDTO("x".repeat(1001))).isEmpty());
    }
}
