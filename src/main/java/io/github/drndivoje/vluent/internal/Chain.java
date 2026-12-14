package io.github.drndivoje.vluent.internal;

import io.github.drndivoje.vluent.api.ValidationError;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/** Holds the {@link Step}s of one validation chain, in the order in which they were added. */
public class Chain {

  private final List<Step<?>> steps = new ArrayList<>();

  public <T> void add(String path, T value, Validator<T> validator) {
    steps.add(new Step<>(path, validator, () -> value));
  }

  public <T> void add(String path, Supplier<T> valueSupplier, Validator<T> validator) {
    steps.add(new Step<>(path, validator, valueSupplier));
  }

  /**
   * Adds one step per element. Elements of a {@link List} with a non-empty path get the path {@code
   * path[index]}; elements of other collections get the path of the collection, because their
   * iteration order has no meaning.
   */
  public <T> void addEach(String path, Collection<T> values, Validator<T> validator) {
    boolean indexed = values instanceof List && path != null && !path.isEmpty();
    int index = 0;
    for (T value : values) {
      add(indexed ? path + "[" + index + "]" : path, value, validator);
      index++;
    }
  }

  public ValidationResult validate() {
    List<ValidationError> errors = new ArrayList<>();
    for (Step<?> step : steps) {
      errors.addAll(step.execute().getErrors());
    }
    return ValidationResult.of(errors);
  }
}
