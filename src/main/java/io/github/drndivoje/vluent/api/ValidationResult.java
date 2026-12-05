package io.github.drndivoje.vluent.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The result of validation returned by {@link Validator}. It contains the error messages in the
 * case of failed validation.
 *
 * <p>Instances are immutable. The list returned by {@link #getErrors()} cannot be modified.
 */
public final class ValidationResult {

  private final List<String> errors;

  private ValidationResult(List<String> errors) {
    // defensive, unmodifiable copy; null elements are allowed because an exception thrown by a
    // validator is reported with its message, which can be null
    this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
  }

  /** The successful validation result */
  public static final ValidationResult SUCCESS = new ValidationResult(List.of());

  /**
   * It creates invalid validation result with concrete message
   *
   * @param message message to add to the invalidation messages
   * @return non-successful/failed {@link ValidationResult} instance with {@param message}
   */
  public static ValidationResult createError(String message) {
    return new ValidationResult(Collections.singletonList(message));
  }

  /**
   * It creates invalid validation result with a list of error messages. The list is copied, so
   * later changes to it do not affect the created result.
   *
   * @param errors the list of error messages to add to the invalidation messages
   * @return non-successful/failed {@link ValidationResult} instance with the provided error
   *     messages
   */
  public static ValidationResult createError(List<String> errors) {
    return new ValidationResult(errors);
  }

  /**
   * It checks it the result is successful
   *
   * @return true if the validation is successful
   */
  public boolean isSuccess() {
    return errors.isEmpty();
  }

  /**
   * It returns all errors in the validation result.
   *
   * @return the unmodifiable list of error messages, empty list if there is no error
   */
  public List<String> getErrors() {
    return errors;
  }
}
