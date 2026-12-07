package io.github.drndivoje.vluent.internal;

import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Single validation step in validation chain. It executes validation on the value using correlated
 * validator and places the errors under the path of the step.
 *
 * @param <T> type of value to validate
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
