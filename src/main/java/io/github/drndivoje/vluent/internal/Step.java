package io.github.drndivoje.vluent.internal;

import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import java.util.function.Supplier;

/**
 * A single step of a validation chain. It validates the supplied value with its validator and
 * places the errors under the path of the step. Exceptions thrown by the supplier or the validator
 * are not caught; a {@code null} result causes a {@link NullPointerException}.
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
    return Validators.run(validator, supplier.get()).at(path);
  }
}
