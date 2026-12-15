package io.github.drndivoje.vluent.api;

import java.util.Objects;

/**
 * The entry point of Vluent: builds reusable, typed validators.
 *
 * <pre>{@code
 * static final Validator<User> USER =
 *     Vluent.validator(User.class)
 *         .field("name", User::name, NOT_BLANK)
 *         .field("birthDate", User::birthDate, LEGAL_AGE)
 *         .each("emails", User::emails, VALID_EMAIL)
 *         .build();
 *
 * ValidationResult result = USER.validate(user);
 * }</pre>
 *
 * <p>Each rule can be given a property path, e.g. {@code birthDate}. The errors of the rule are
 * reported under this path. Paths of nested validators are combined: an error with the path {@code
 * zipCode}, reported by an address validator applied to {@code address}, is reported as {@code
 * address.zipCode}. See {@link ValidatorBuilder} for all rule types.
 */
public final class Vluent {

  private Vluent() {}

  /**
   * Starts building a validator for objects of the given type. The type is used only to infer the
   * type parameter of the builder.
   *
   * @param type the class of the validated objects
   * @param <T> the type of the validated objects
   * @return a new, empty builder
   * @throws NullPointerException if {@code type} is {@code null}
   */
  public static <T> ValidatorBuilder<T> validator(Class<T> type) {
    Objects.requireNonNull(type, "type must not be null");
    return new ValidatorBuilder<>();
  }
}
