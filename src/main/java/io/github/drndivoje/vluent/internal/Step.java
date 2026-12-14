package io.github.drndivoje.vluent.internal;

import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A single step of a validation chain. It validates the supplied value with its validator and
 * places the errors under the path of the step. An exception thrown by the supplier or the
 * validator, or a {@code null} result, is reported as an error.
 *
 * @param <T> the type of the value to validate
 */
public class Step<T> {

  private final String path;
  private final Validator<T> validator;
  private final Supplier<T> supplier;

  Step(String path, Validator<T> validator, Supplier<T> supplier) {
    this.path = path == null ? "" : path;
    this.validator = validator;
    this.supplier = supplier;
  }

  public ValidationResult execute() {
    ValidationResult result;
    try {
      result =
          Objects.requireNonNull(
              validator.validate(supplier.get()),
              () -> "Validator " + validator.getClass().getName() + " returned null");
    } catch (Exception e) {
      String message = e.getMessage() != null ? e.getMessage() : e.getClass().getName();
      result = ValidationResult.invalid(message);
    }
    return result.at(path);
  }
}
