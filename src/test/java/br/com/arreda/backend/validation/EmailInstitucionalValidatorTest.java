package br.com.arreda.backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorFactory;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cobre a S8-05: domínio válido, domínio inválido, maiúsculas/minúsculas,
 * subdomínio parecido e lista de domínios configurável (sem recompilar).
 * A fábrica abaixo injeta a lista de domínios direto no validator,
 * simulando o que o Spring faz com a propriedade em produção.
 */
class EmailInstitucionalValidatorTest {

    private static final String DOMINIOS_PADRAO = "ifmg.edu.br,academico.ifmg.edu.br";

    record Formulario(@EmailInstitucional String email) {}

    private Validator validatorCom(String dominiosConfigurados) {
        var config = Validation.byDefaultProvider().configure();
        config.constraintValidatorFactory(new ConstraintValidatorFactory() {
            @Override
            public <T extends ConstraintValidator<?, ?>> T getInstance(Class<T> key) {
                if (key == EmailInstitucionalValidator.class) {
                    return key.cast(new EmailInstitucionalValidator(dominiosConfigurados));
                }
                try {
                    return key.getConstructor().newInstance();
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("Não foi possível criar " + key.getSimpleName(), e);
                }
            }

            @Override
            public void releaseInstance(ConstraintValidator<?, ?> instance) {
                // nada a liberar
            }
        });
        ValidatorFactory factory = config.buildValidatorFactory();
        return factory.getValidator();
    }

    private Set<String> mensagens(String email, String dominiosConfigurados) {
        return validatorCom(dominiosConfigurados).validate(new Formulario(email)).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    @Test
    void dominioIfmg_aceito() {
        assertTrue(mensagens("joao@ifmg.edu.br", DOMINIOS_PADRAO).isEmpty());
    }

    @Test
    void dominioAcademicoComRa_aceito() {
        assertTrue(mensagens("1234567@academico.ifmg.edu.br", DOMINIOS_PADRAO).isEmpty());
    }

    @Test
    void emailEmMaiusculas_aceito() {
        assertTrue(mensagens("Joao@ACADEMICO.IFMG.EDU.BR", DOMINIOS_PADRAO).isEmpty());
    }

    @Test
    void dominioExterno_rejeitadoComMensagemQueListaOsDominios() {
        Set<String> mensagens = mensagens("joao@gmail.com", DOMINIOS_PADRAO);
        assertEquals(1, mensagens.size());
        String mensagem = mensagens.iterator().next();
        assertTrue(mensagem.contains("@ifmg.edu.br"), "mensagem deve listar os domínios: " + mensagem);
        assertTrue(mensagem.contains("@academico.ifmg.edu.br"), "mensagem deve listar os domínios: " + mensagem);
    }

    @Test
    void subdominioParecido_rejeitado() {
        // ifmg.edu.br.invasor.com termina com ifmg.edu.br, mas o domínio inteiro não é permitido
        assertEquals(1, mensagens("fulano@ifmg.edu.br.invasor.com", DOMINIOS_PADRAO).size());
    }

    @Test
    void listaDeDominiosConfiguravel_mudaComportamento() {
        assertTrue(mensagens("aluno@usp.br", "usp.br").isEmpty());
        assertEquals(1, mensagens("joao@ifmg.edu.br", "usp.br").size());
        // espaços e vírgula sobrando são tolerados no parse
        assertTrue(mensagens("aluno@ufmg.br", " usp.br , ufmg.br , ").isEmpty());
    }

    @Test
    void emailNuloOuEmBranco_delegadoParaNotBlank() {
        assertTrue(mensagens(null, DOMINIOS_PADRAO).isEmpty());
        assertTrue(mensagens("   ", DOMINIOS_PADRAO).isEmpty());
    }

    @Test
    void formatoInvalido_delegadoParaEmail() {
        assertTrue(mensagens("email-sem-arroba", DOMINIOS_PADRAO).isEmpty());
    }
}
