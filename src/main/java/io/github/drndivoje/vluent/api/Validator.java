package io.github.drndivoje.vluent.api;

/**
 * Validates a single value of type {@code T}.
 *
 * <p>This is the central extension point of Vluent. Implementations should be stateless and
 * thread-safe, so that a single instance can be reused across validation chains. Because this is a
 * functional interface, a validator is usually written as a lambda:
 *
 * <pre>{@code
 * Validator<String> NOT_BLANK =
 *     value -> value != null && !value.isBlank()
 *         ? ValidationResult.valid()
 *         : ValidationResult.invalid("not.blank", "must not be blank");
 * }</pre>
 *
 * <p>A validator must not return {@code null}. If it returns {@code null} or throws an exception
 * while running in a {@link Vluent.ChainedValidator}, the step is reported as invalid.
 *
 * @param <T> the type of the value to validate
 */
public interface Validator<T> {
  /**
   * Validates the given value.
   *
   * @param value the value to validate; may be {@code null}
   * @return the result of the validation, never {@code null}
   */
  ValidationResult validate(T value);

  /**
   * Returns a validator that inverts the result of this validator. If this validator returns a
   * valid result, the inverted validator returns an invalid result with the code {@link
   * ValidationError#DEFAULT_CODE} and the message {@code "Inverted validation failed for value:
   * <value>"}. If this validator returns an invalid result, the inverted validator returns a valid
   * result.
   *
   * @return the inverted validator
   */
  default Validator<T> invert() {
    return value ->
        validate(value).isValid()
            ? ValidationResult.invalid("Inverted validation failed for value: " + value)
            : ValidationResult.valid();
  }
}
