package br.com.arreda.backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Value;

import java.util.Arrays;
import java.util.List;

/**
 * Compara o domínio do e-mail (sempre em minúsculas) com a lista configurada
 * em {@code arreda.dominios-permitidos}. E-mails nulos, em branco ou com
 * formato inválido são considerados válidos aqui: quem os cobre são
 * {@code @NotBlank} e {@code @Email}, evitando mensagens duplicadas.
 */
public class EmailInstitucionalValidator implements ConstraintValidator<EmailInstitucional, String> {

    private final List<String> dominiosPermitidos;

    public EmailInstitucionalValidator(
            @Value("${arreda.dominios-permitidos}") String dominiosConfigurados) {
        this.dominiosPermitidos = Arrays.stream(dominiosConfigurados.split(","))
                .map(dominio -> dominio.trim().toLowerCase())
                .filter(dominio -> !dominio.isEmpty())
                .toList();
    }

    @Override
    public boolean isValid(String email, ConstraintValidatorContext context) {
        if (email == null || email.isBlank()) {
            return true; // @NotBlank cuida do preenchimento
        }
        int posicaoArroba = email.lastIndexOf('@');
        if (posicaoArroba <= 0 || email.indexOf('@') != posicaoArroba) {
            return true; // @Email cuida do formato
        }
        String dominio = email.substring(posicaoArroba + 1).toLowerCase();
        if (dominiosPermitidos.contains(dominio)) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(mensagem()).addConstraintViolation();
        return false;
    }

    private String mensagem() {
        String dominiosFormatados = dominiosPermitidos.stream()
                .map(dominio -> "@" + dominio)
                .reduce((a, b) -> a + " ou " + b)
                .orElse("");
        return "Use seu e-mail institucional do IFMG (" + dominiosFormatados + ")";
    }
}
