package io.github.drndivoje.vluent.api;

import io.github.drndivoje.vluent.internal.beanvalidation.VluentJakartaBeanValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A Jakarta Bean Validation constraint that runs Vluent validators on the annotated class.
 *
 * <p>It lets Vluent validators take part in standard Bean Validation, e.g. with Hibernate Validator
 * or with Spring's {@code @Valid} support:
 *
 * <pre>{@code
 * @ValidateBeanWith({UserValidator.class})
 * public record User(String name, LocalDate birthDate) {}
 * }</pre>
 *
 * <p>Each {@link ValidationError} returned by the validators is reported as a separate constraint
 * violation, with the error's path as the property path and the error's message as the violation
 * message. Error codes and message arguments are not reported, because a constraint violation
 * cannot carry them.
 *
 * <p>Each validator class must be public and have a public no-argument constructor. Jakarta Bean
 * Validation is an optional dependency of Vluent; it must be on the class path when this annotation
 * is used.
 */
@Documented
@Constraint(validatedBy = VluentJakartaBeanValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidateBeanWith {
  /**
   * The default message of the constraint violation. It is used only if no validator reports its
   * own error; otherwise the messages of the Vluent errors are reported instead.
   *
   * @return the default message
   */
  String message() default "Validation failed";

  /**
   * The validation groups to which this constraint belongs, as defined by the Bean Validation
   * specification.
   *
   * @return the validation groups
   */
  Class<?>[] groups() default {};

  /**
   * The payload associated with this constraint, as defined by the Bean Validation specification.
   *
   * @return the constraint payload
   */
  Class<? extends Payload>[] payload() default {};

  /**
   * The Vluent validator classes to run on the annotated object, in the order in which they are
   * executed. All of them are executed, and the errors of all of them are reported.
   *
   * @return the validator classes
   */
  Class<? extends Validator<?>>[] value() default {};
}
