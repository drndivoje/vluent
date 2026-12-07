package io.github.drndivoje.vluent.api;

import io.github.drndivoje.vluent.internal.AnnotationResolution;
import io.github.drndivoje.vluent.internal.Chain;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The entry point for creating a validation chain. Adding validation steps does not run the
 * validation. The validation is run by {@link ChainedValidator#validate()} and {@link
 * ChainedValidator#validateAndConvert(Function)}.
 *
 * <p>Each step can be given a property path, e.g. {@code on("birthDate", user.birthDate(),
 * LEGAL_AGE)}. The errors of the step are reported under this path. Paths of nested validators are
 * combined, e.g. {@code zipCode} reported by an address validator applied on {@code address}
 * becomes {@code address.zipCode}.
 */
public final class Vluent {

  private Vluent() {}

  /**
   * Creates an empty validation chain.
   *
   * @return the new validation chain
   */
  public static ChainedValidator createValidation() {
    return new ChainedValidator();
  }

  /**
   * Creates a validation chain with the validators declared by {@link ValidateWith} on the fields
   * of the object's class. The errors are reported under the field names. This method does not run
   * the validation.
   *
   * @param toValidate the object to validate
   * @param <T> the type of the object
   * @return the validation chain
   */
  public static <T> ChainedValidator scan(T toValidate) {
    ChainedValidator chainedValidator = new ChainedValidator();
    for (Field field : toValidate.getClass().getDeclaredFields()) {
      List<Validator<Object>> validators =
          AnnotationResolution.resolveValidateWithAnnotation(field);
      if (!validators.isEmpty()) {
        Object fieldValue = getFieldValue(field, toValidate);
        for (Validator<Object> validator : validators) {
          chainedValidator.on(field.getName(), fieldValue, validator);
        }
      }
    }
    return chainedValidator;
  }

  /** The conditional part of a chain, created by {@link ChainedValidator#when(Precondition)}. */
  public static final class PreconditionValidation {

    private final Precondition precondition;
    private final ChainedValidator chain;

    private PreconditionValidation(Precondition precondition, ChainedValidator chain) {
      this.precondition = precondition;
      this.chain = chain;
    }

    /**
     * If the precondition is true, adds a step that validates the value.
     *
     * @param value the value to validate
     * @param validator the validator
     * @param <T> the type of the value
     * @return the validation chain
     */
    public <T> ChainedValidator then(T value, Validator<T> validator) {
      return then("", value, validator);
    }

    /**
     * If the precondition is true, adds a step that validates the value and reports its errors
     * under the given path.
     *
     * @param path the property path of the value
     * @param value the value to validate
     * @param validator the validator
     * @param <T> the type of the value
     * @return the validation chain
     */
    public <T> ChainedValidator then(String path, T value, Validator<T> validator) {
      if (precondition.get()) {
        chain.on(path, value, validator);
      }
      return chain;
    }

    /**
     * If the precondition is true, adds one step per element of the collection.
     *
     * @param values the values to validate
     * @param validator the validator
     * @param <T> the type of the values
     * @return the validation chain
     */
    public <T> ChainedValidator thenEach(Collection<T> values, Validator<T> validator) {
      return thenEach("", values, validator);
    }

    /**
     * If the precondition is true, adds one step per element of the collection. See {@link
     * ChainedValidator#onEach(String, Collection, Validator)} for the reported paths.
     *
     * @param path the property path of the collection
     * @param values the values to validate
     * @param validator the validator
     * @param <T> the type of the values
     * @return the validation chain
     */
    public <T> ChainedValidator thenEach(
        String path, Collection<T> values, Validator<T> validator) {
      if (precondition.get()) {
        chain.onEach(path, values, validator);
      }
      return chain;
    }
  }

  /** A chain of validation steps. */
  public static final class ChainedValidator {

    private final Chain chain = new Chain();

    private ChainedValidator() {}

    /**
     * Adds a step that validates the value. Its errors refer to the validated object itself, unless
     * the validator sets a path with {@link ValidationResult#at(String)}.
     *
     * @param value the value to validate
     * @param validator the validator
     * @param <T> the type of the value
     * @return this chain
     */
    public <T> ChainedValidator on(T value, Validator<T> validator) {
      return on("", value, validator);
    }

    /**
     * Adds a step that validates the value and reports its errors under the given path.
     *
     * @param path the property path of the value, e.g. {@code birthDate}
     * @param value the value to validate
     * @param validator the validator
     * @param <T> the type of the value
     * @return this chain
     */
    public <T> ChainedValidator on(String path, T value, Validator<T> validator) {
      chain.add(path, value, validator);
      return this;
    }

    /**
     * Adds a step that validates the value returned by the supplier. The supplier is called when
     * the chain is validated.
     *
     * @param valueSupplier the supplier of the value
     * @param validator the validator
     * @param <T> the type of the value
     * @return this chain
     */
    public <T> ChainedValidator onLazy(Supplier<T> valueSupplier, Validator<T> validator) {
      return onLazy("", valueSupplier, validator);
    }

    /**
     * Adds a step that validates the value returned by the supplier and reports its errors under
     * the given path. The supplier is called when the chain is validated.
     *
     * @param path the property path of the value
     * @param valueSupplier the supplier of the value
     * @param validator the validator
     * @param <T> the type of the value
     * @return this chain
     */
    public <T> ChainedValidator onLazy(
        String path, Supplier<T> valueSupplier, Validator<T> validator) {
      chain.add(path, valueSupplier, validator);
      return this;
    }

    /**
     * Adds one step per element of the collection.
     *
     * @param values the values to validate
     * @param validator the validator
     * @param <T> the type of the values
     * @return this chain
     */
    public <T> ChainedValidator onEach(Collection<T> values, Validator<T> validator) {
      return onEach("", values, validator);
    }

    /**
     * Adds one step per element of the collection. Errors of {@link List} elements are reported
     * under {@code path[index]}, e.g. {@code emails[1]}. Errors of elements of other collections
     * are reported under {@code path}, because their order has no meaning.
     *
     * @param path the property path of the collection
     * @param values the values to validate
     * @param validator the validator
     * @param <T> the type of the values
     * @return this chain
     */
    public <T> ChainedValidator onEach(String path, Collection<T> values, Validator<T> validator) {
      chain.addEach(path, values, validator);
      return this;
    }

    /**
     * Starts a conditional step. The precondition is evaluated when {@code then(...)} or {@code
     * thenEach(...)} is called.
     *
     * @param precondition the precondition
     * @return the conditional part of the chain
     */
    public PreconditionValidation when(Precondition precondition) {
      return new PreconditionValidation(precondition, this);
    }

    /**
     * Runs all steps and returns the combined result.
     *
     * @return the result of the validation
     */
    public ValidationResult validate() {
      return chain.validate();
    }

    /**
     * Runs all steps and converts the result.
     *
     * @param converter the converter
     * @param <R> the type of the converted result
     * @return the converted result
     */
    public <R> R validateAndConvert(Function<ValidationResult, R> converter) {
      return converter.apply(validate());
    }
  }

  private static Object getFieldValue(Field field, Object root) {
    field.setAccessible(true);
    try {
      return field.get(root);
    } catch (IllegalAccessException e) {
      throw new IllegalStateException(e);
    }
  }
}
