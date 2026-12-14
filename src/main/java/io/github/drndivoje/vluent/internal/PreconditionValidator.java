package io.github.drndivoje.vluent.internal;

import io.github.drndivoje.vluent.api.Precondition;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;

/**
 * A validator that delegates to another validator only if a {@link Precondition} is satisfied. The
 * precondition is evaluated on every validation; if it is not satisfied, the result is valid.
 *
 * @param <T> the type of the value to validate
 */
public class PreconditionValidator<T> implements Validator<T> {

  private final Validator<T> validator;
  private final Precondition precondition;

  public PreconditionValidator(Precondition precondition, Validator<T> validator) {

    this.validator = validator;
    this.precondition = precondition;
  }

  @Override
  public ValidationResult validate(T value) {
    if (precondition.get()) {
      return validator.validate(value);
    } else {
      return ValidationResult.valid();
    }
  }
}
