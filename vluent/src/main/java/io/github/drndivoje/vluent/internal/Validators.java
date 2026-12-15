package io.github.drndivoje.vluent.internal;

import io.github.drndivoje.vluent.api.ValidationError;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/** Internal building blocks for validators. Not part of the public API. */
public final class Validators {

  private Validators() {}

  /**
   * Runs the validator and checks that it returned a result.
   *
   * @throws NullPointerException if the validator returned {@code null}
   */
  public static <V> ValidationResult run(Validator<? super V> validator, V value) {
    return Objects.requireNonNull(
        validator.validate(value),
        () -> "Validator " + validator.getClass().getName() + " returned null");
  }

  /** Combines the errors of the given results, in order. */
  public static ValidationResult merge(List<ValidationResult> results) {
    List<ValidationError> errors = new ArrayList<>();
    for (ValidationResult result : results) {
      errors.addAll(result.getErrors());
    }
    return ValidationResult.of(errors);
  }

  /** A validator that applies {@code validator} to a property and reports under {@code path}. */
  public static <T, V> Validator<T> property(
      String path, Function<? super T, ? extends V> extractor, Validator<? super V> validator) {
    return value -> run(validator, extractor.apply(value)).at(path);
  }

  /**
   * A validator that applies {@code validator} to each element of a collection property. Elements
   * of a {@link List} are reported under {@code path[index]} if the path is not empty; elements of
   * other collections under {@code path}. A {@code null} collection is treated as empty.
   */
  public static <T, V> Validator<T> each(
      String path,
      Function<? super T, ? extends Collection<? extends V>> extractor,
      Validator<? super V> validator) {
    return value -> {
      Collection<? extends V> elements = extractor.apply(value);
      if (elements == null) {
        return ValidationResult.valid();
      }
      boolean indexed = elements instanceof List && !path.isEmpty();
      List<ValidationResult> results = new ArrayList<>(elements.size());
      int index = 0;
      for (V element : elements) {
        results.add(run(validator, element).at(indexed ? path + "[" + index + "]" : path));
        index++;
      }
      return merge(results);
    };
  }

  /** A validator that runs {@code validator} only if the condition is true for the value. */
  public static <T> Validator<T> conditional(
      Predicate<? super T> condition, Validator<? super T> validator) {
    return value -> condition.test(value) ? run(validator, value) : ValidationResult.valid();
  }

  /**
   * A validator that runs all validators in order and collects their errors. A {@code null} value
   * is valid.
   */
  public static <T> Validator<T> all(List<Validator<? super T>> validators) {
    List<Validator<? super T>> copy = List.copyOf(validators);
    return value -> {
      if (value == null) {
        return ValidationResult.valid();
      }
      List<ValidationResult> results = new ArrayList<>(copy.size());
      for (Validator<? super T> validator : copy) {
        results.add(run(validator, value));
      }
      return merge(results);
    };
  }

  /** Returns the result with every error mapped by the given function. */
  public static ValidationResult mapErrors(
      ValidationResult result, Function<ValidationError, ValidationError> mapper) {
    if (result.isValid()) {
      return result;
    }
    return ValidationResult.of(result.getErrors().stream().map(mapper).toList());
  }
}
