package io.github.drndivoje.vluent.api;

import java.util.Arrays;
import java.util.List;

/**
 * The result of a validation: either valid, or invalid with a list of {@link ValidationError}s.
 *
 * <p>Instances are immutable.
 */
public final class ValidationResult {

  private static final ValidationResult VALID = new ValidationResult(List.of());

  private final List<ValidationError> errors;

  private ValidationResult(List<ValidationError> errors) {
    this.errors = List.copyOf(errors);
  }

  /**
   * Returns the valid result.
   *
   * @return the valid result, without errors
   */
  public static ValidationResult valid() {
    return VALID;
  }

  /**
   * Creates an invalid result with one error that has the code {@link
   * ValidationError#DEFAULT_CODE}.
   *
   * @param message the error message
   * @return the invalid result
   */
  public static ValidationResult invalid(String message) {
    return invalid(ValidationError.DEFAULT_CODE, message);
  }

  /**
   * Creates an invalid result with one error.
   *
   * @param code the error code, e.g. {@code age.min}
   * @param message the default error message
   * @param args the positional message arguments
   * @return the invalid result
   */
  public static ValidationResult invalid(String code, String message, Object... args) {
    return new ValidationResult(
        List.of(new ValidationError("", code, message, args == null ? null : Arrays.asList(args))));
  }

  /**
   * Creates a result from the given errors. The result is valid if the list is empty.
   *
   * @param errors the errors
   * @return the result
   */
  public static ValidationResult of(List<ValidationError> errors) {
    return errors.isEmpty() ? VALID : new ValidationResult(errors);
  }

  /**
   * Returns this result with all error paths placed under the given path. It is used by a validator
   * of an object to point to one of its properties, e.g. {@code
   * ValidationResult.invalid("date.order", "must be after the start date").at("endDate")}.
   *
   * @param path the path relative to the validated object
   * @return the result with the updated paths
   */
  public ValidationResult at(String path) {
    if (errors.isEmpty() || path == null || path.isEmpty()) {
      return this;
    }
    return new ValidationResult(errors.stream().map(error -> error.under(path)).toList());
  }

  /**
   * Checks if the result is valid.
   *
   * @return {@code true} if there are no errors
   */
  public boolean isValid() {
    return errors.isEmpty();
  }

  /**
   * Returns the errors.
   *
   * @return the unmodifiable list of errors, empty if the result is valid
   */
  public List<ValidationError> getErrors() {
    return errors;
  }

  /**
   * Returns the error messages.
   *
   * @return the unmodifiable list of error messages, empty if the result is valid
   */
  public List<String> getMessages() {
    return errors.stream().map(ValidationError::message).toList();
  }

  @Override
  public String toString() {
    return isValid() ? "ValidationResult[valid]" : "ValidationResult" + errors;
  }
}
