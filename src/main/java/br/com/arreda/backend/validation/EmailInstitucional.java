package br.com.arreda.backend.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Restringe o campo ao domínio institucional do IFMG. A lista de domínios
 * permitidos vem da propriedade {@code arreda.dominios-permitidos} e pode ser
 * alterada sem recompilar. O formato do e-mail continua sob responsabilidade
 * de {@code @Email}; o preenchimento, de {@code @NotBlank}.
 */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = EmailInstitucionalValidator.class)
public @interface EmailInstitucional {

    String message() default "Use seu e-mail institucional do IFMG (@ifmg.edu.br ou @academico.ifmg.edu.br)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
