package io.github.drndivoje.vluent.api;

/**
 * Interface to implement validation on single value
 *
 * @param <T> the type of value to be validated
 */
public interface Validator<T> {
  /**
   * It validates the value
   *
   * @param value the value to be validated
   * @return the result of validation
   */
  ValidationResult validate(T value);

  /**
   * It inverts the validation result. If this validator returns a valid result, the inverted
   * validator returns an invalid result with the code {@link ValidationError#DEFAULT_CODE} and the
   * message {@code "Inverted validation failed for value: <value>"}. If this validator returns an
   * invalid result, the inverted validator returns a valid result.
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
