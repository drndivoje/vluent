package io.github.drndivoje.vluent.api;

import io.github.drndivoje.vluent.internal.AnnotationResolution;
import io.github.drndivoje.vluent.internal.Chain;
import io.github.drndivoje.vluent.internal.PreconditionValidator;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The entry point of Vluent: creates validation chains.
 *
 * <pre>{@code
 * ValidationResult result =
 *     Vluent.createValidation()
 *         .on("name", user.name(), NOT_BLANK)
 *         .on("birthDate", user.birthDate(), LEGAL_AGE)
 *         .onEach("emails", user.emails(), VALID_EMAIL)
 *         .validate();
 * }</pre>
 *
 * <p>Adding steps to a chain does not run the validation. All steps are executed, in the order in
 * which they were added, when {@link ChainedValidator#validate()} or {@link
 * ChainedValidator#validateAndConvert(Function)} is called. The validation does not stop at the
 * first error: the result contains the errors of all steps.
 *
 * <p>Each step can be given a property path, e.g. {@code birthDate}. The errors of the step are
 * reported under this path. Paths of nested validators are combined: an error with the path {@code
 * zipCode}, reported by an address validator applied to {@code address}, is reported as {@code
 * address.zipCode}.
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
   * Creates a validation chain from the {@link ValidateWith} annotations on the fields of the
   * object's class. Each declared validator becomes a step whose errors are reported under the name
   * of the field. Fields inherited from superclasses are not scanned. This method does not run the
   * validation.
   *
   * <p>The field values are read reflectively when this method is called. On the module path, the
   * package of the object's class must be opened to the {@code io.github.drndivoje.vluent} module.
   *
   * @param toValidate the object to validate
   * @param <T> the type of the object
   * @return a new validation chain, to which further steps can be added
   * @throws IllegalStateException if a validator class cannot be instantiated or a field cannot be
   *     read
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

  /**
   * The conditional part of a validation chain, created by {@link
   * ChainedValidator#when(Precondition)}. Call one of the {@code then} methods to add the
   * conditional step and continue with the chain.
   */
  public static final class PreconditionValidation {

    private final Precondition precondition;
    private final ChainedValidator chain;

    private PreconditionValidation(Precondition precondition, ChainedValidator chain) {
      this.precondition = precondition;
      this.chain = chain;
    }

    /**
     * Adds a step that validates the value only if the precondition is satisfied. The precondition
     * is evaluated when the chain is validated.
     *
     * @param value the value to validate
     * @param validator the validator to apply to the value
     * @param <T> the type of the value
     * @return the validation chain, to which further steps can be added
     */
    public <T> ChainedValidator then(T value, Validator<T> validator) {
      return then("", value, validator);
    }

    /**
     * Adds a step that validates the value only if the precondition is satisfied, and reports its
     * errors under the given path. Both the precondition and the validator are evaluated when the
     * chain is validated, not when this method is called.
     *
     * @param path the property path of the value, e.g. {@code birthDate}
     * @param value the value to validate
     * @param validator the validator to apply to the value
     * @param <T> the type of the value
     * @return the validation chain, to which further steps can be added
     */
    public <T> ChainedValidator then(String path, T value, Validator<T> validator) {
      chain.on(path, value, new PreconditionValidator<>(precondition, validator));
      return chain;
    }

    /**
     * Adds one step per element of the collection. Each element is validated only if the
     * precondition is satisfied. The precondition is evaluated when the chain is validated, once
     * per element.
     *
     * @param values the values to validate
     * @param validator the validator to apply to each element
     * @param <T> the type of the elements
     * @return the validation chain, to which further steps can be added
     */
    public <T> ChainedValidator thenEach(Collection<T> values, Validator<T> validator) {
      return thenEach("", values, validator);
    }

    /**
     * Adds one step per element of the collection. Each element is validated only if the
     * precondition is satisfied. The precondition is evaluated when the chain is validated, once
     * per element. See {@link ChainedValidator#onEach(String, Collection, Validator)} for the paths
     * under which the errors are reported.
     *
     * @param path the property path of the collection, e.g. {@code emails}
     * @param values the values to validate
     * @param validator the validator to apply to each element
     * @param <T> the type of the elements
     * @return the validation chain, to which further steps can be added
     */
    public <T> ChainedValidator thenEach(
        String path, Collection<T> values, Validator<T> validator) {
      chain.onEach(path, values, new PreconditionValidator<>(precondition, validator));
      return chain;
    }
  }

  /**
   * A chain of validation steps, created by {@link Vluent#createValidation()} or {@link
   * Vluent#scan(Object)}. Steps are added with the fluent {@code on...} and {@code when} methods,
   * and executed by {@link #validate()}.
   *
   * <p>Instances are mutable and not thread-safe. A chain can be validated more than once; each
   * call executes all steps again.
   */
  public static final class ChainedValidator {

    private final Chain chain = new Chain();

    private ChainedValidator() {}

    /**
     * Adds a step that validates the value. Its errors refer to the validated object itself, unless
     * the validator sets a path with {@link ValidationResult#at(String)}.
     *
     * @param value the value to validate
     * @param validator the validator to apply to the value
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
     * @param validator the validator to apply to the value
     * @param <T> the type of the value
     * @return this chain
     */
    public <T> ChainedValidator on(String path, T value, Validator<T> validator) {
      chain.add(path, value, validator);
      return this;
    }

    /**
     * Adds a step that validates the value returned by the supplier. The supplier is called when
     * the chain is validated, not when this method is called. Use it for values that are expensive
     * to compute or that may change before the validation. If the supplier throws an exception, the
     * step is reported as invalid.
     *
     * @param valueSupplier the supplier of the value
     * @param validator the validator to apply to the value
     * @param <T> the type of the value
     * @return this chain
     */
    public <T> ChainedValidator onLazy(Supplier<T> valueSupplier, Validator<T> validator) {
      return onLazy("", valueSupplier, validator);
    }

    /**
     * Adds a step that validates the value returned by the supplier and reports its errors under
     * the given path. The supplier is called when the chain is validated, not when this method is
     * called. If the supplier throws an exception, the step is reported as invalid.
     *
     * @param path the property path of the value, e.g. {@code birthDate}
     * @param valueSupplier the supplier of the value
     * @param validator the validator to apply to the value
     * @param <T> the type of the value
     * @return this chain
     */
    public <T> ChainedValidator onLazy(
        String path, Supplier<T> valueSupplier, Validator<T> validator) {
      chain.add(path, valueSupplier, validator);
      return this;
    }

    /**
     * Adds one step per element of the collection. The errors refer to the validated object itself,
     * unless the validator sets a path.
     *
     * @param values the values to validate
     * @param validator the validator to apply to each element
     * @param <T> the type of the elements
     * @return this chain
     */
    public <T> ChainedValidator onEach(Collection<T> values, Validator<T> validator) {
      return onEach("", values, validator);
    }

    /**
     * Adds one step per element of the collection. Errors of {@link List} elements are reported
     * under {@code path[index]}, e.g. {@code emails[1]}. Errors of elements of other collections,
     * such as a {@link java.util.Set}, are reported under {@code path}, because their iteration
     * order is not meaningful. The elements are captured when this method is called.
     *
     * @param path the property path of the collection, e.g. {@code emails}
     * @param values the values to validate
     * @param validator the validator to apply to each element
     * @param <T> the type of the elements
     * @return this chain
     */
    public <T> ChainedValidator onEach(String path, Collection<T> values, Validator<T> validator) {
      chain.addEach(path, values, validator);
      return this;
    }

    /**
     * Starts a conditional step. The step itself is added by one of the {@code then} or {@code
     * thenEach} methods of the returned object. The precondition is evaluated when the chain is
     * validated, not when this method is called.
     *
     * @param precondition the condition that must be satisfied for the step to be executed
     * @return the conditional part of the chain
     */
    public PreconditionValidation when(Precondition precondition) {
      return new PreconditionValidation(precondition, this);
    }

    /**
     * Executes all steps, in the order in which they were added, and returns the combined result.
     * All steps are executed, even if an earlier step fails.
     *
     * @return the result of the validation, containing the errors of all steps; valid if no step
     *     reported an error
     */
    public ValidationResult validate() {
      return chain.validate();
    }

    /**
     * Executes all steps, like {@link #validate()}, and converts the result with the given
     * function. It is useful for mapping the result to a domain-specific type, or for throwing an
     * exception if the result is invalid.
     *
     * @param converter the function that converts the validation result
     * @param <R> the type of the converted result
     * @return the value returned by the converter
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
