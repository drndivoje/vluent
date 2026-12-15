package io.github.drndivoje.vluent.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the validators to apply to the annotated field when its object is validated with {@link
 * Vluent#scan(Object)}.
 *
 * <pre>{@code
 * class User {
 *   @ValidateWith({NotBlankValidator.class, MaxLengthValidator.class})
 *   private String name;
 * }
 * }</pre>
 *
 * <p>Each validator class must be public and have a public no-argument constructor. Errors are
 * reported under the name of the field.
 *
 * @deprecated Relies on reflection and does not check validator types against field types. Build a
 *     validator with {@link Vluent#validator(Class)} instead.
 */
@Deprecated(since = "0.0.6", forRemoval = true)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidateWith {

  /**
   * The validator classes to apply to the field, in the order in which they are executed.
   *
   * @return the validator classes
   */
  Class<? extends Validator<?>>[] value() default {};
}
