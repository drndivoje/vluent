package io.github.drndivoje.vluent.api;

import io.github.drndivoje.vluent.internal.Validators;
import java.util.List;
import java.util.Objects;

/**
 * Validates a single value of type {@code T}.
 *
 * <p>This is the central extension point of Vluent. Implementations should be stateless and
 * thread-safe, so that a single instance can be reused. Because this is a functional interface, a
 * validator is usually written as a lambda:
 *
 * <pre>{@code
 * Validator<String> NOT_BLANK =
 *     value -> value != null && !value.isBlank()
 *         ? ValidationResult.valid()
 *         : ValidationResult.invalid("not.blank", "must not be blank");
 * }</pre>
 *
 * <p>Validators for whole objects are built with {@link Vluent#validator(Class)}. Validators are
 * combined with {@link #and(Validator)} and {@link #andThen(Validator)}, and their errors are
 * customised with {@link #withCode(String)} and {@link #withMessage(String)}.
 *
 * <p>A validator must not return {@code null}; Vluent throws a {@link NullPointerException} if it
 * does. Exceptions thrown by a validator are not caught: they indicate a bug, not an invalid value.
 *
 * @param <T> the type of the value to validate
 */
@FunctionalInterface
public interface Validator<T> {
  /**
   * Validates the given value.
   *
   * @param value the value to validate; may be {@code null}
   * @return the result of the validation, never {@code null}
   */
  ValidationResult validate(T value);

  /**
   * Returns a validator that runs this validator and then {@code other}, and reports the errors of
   * both. Use it when all problems of a value should be reported at once.
   *
   * <pre>{@code
   * Validator<String> PASSWORD = MIN_LENGTH_8.and(HAS_DIGIT).and(HAS_UPPER_CASE);
   * }</pre>
   *
   * <p>{@code other} may validate a more specific type than this validator. The combined validator
   * then validates that type, e.g. {@code notNull().and(past())} is a {@code Validator<LocalDate>}.
   *
   * @param other the validator to run after this one
   * @param <U> the type validated by the combined validator
   * @return a validator that collects the errors of both validators
   * @throws NullPointerException if {@code other} is {@code null}
   */
  default <U extends T> Validator<U> and(Validator<? super U> other) {
    Objects.requireNonNull(other, "other must not be null");
    return value ->
        Validators.merge(List.of(Validators.run(this, value), Validators.run(other, value)));
  }

  /**
   * Returns a validator that runs {@code other} only if this validator reports no errors. Use it
   * when a later check makes no sense if an earlier one fails, e.g. checking the format of a value
   * that is missing.
   *
   * <pre>{@code
   * Validator<String> EMAIL = NOT_BLANK.andThen(EMAIL_FORMAT);
   * }</pre>
   *
   * <p>{@code other} may validate a more specific type than this validator. The combined validator
   * then validates that type, e.g. {@code notNull().andThen(email())} is a {@code
   * Validator<CharSequence>}.
   *
   * @param other the validator to run if this one passes
   * @param <U> the type validated by the combined validator
   * @return a validator that stops at the first failing validator
   * @throws NullPointerException if {@code other} is {@code null}
   */
  default <U extends T> Validator<U> andThen(Validator<? super U> other) {
    Objects.requireNonNull(other, "other must not be null");
    return value -> {
      ValidationResult result = Validators.run(this, value);
      return result.isValid() ? Validators.run(other, value) : result;
    };
  }

  /**
   * Returns a validator that reports the errors of this validator with the given code. Paths,
   * messages and arguments are kept.
   *
   * <pre>{@code
   * Validator<LocalDate> LEGAL_AGE = OLDER_THAN_18.withCode("age.min");
   * }</pre>
   *
   * @param code the error code, e.g. {@code age.min}
   * @param <U> the type validated by the returned validator; inferred from the context, e.g. {@code
   *     Validator<String> NAME = notBlank().withMessage("...")}
   * @return a validator that reports its errors with the given code
   * @throws NullPointerException if {@code code} is {@code null}
   */
  default <U extends T> Validator<U> withCode(String code) {
    Objects.requireNonNull(code, "code must not be null");
    return value ->
        Validators.mapErrors(
            Validators.run(this, value),
            error -> new ValidationError(error.path(), code, error.message(), error.args()));
  }

  /**
   * Returns a validator that reports the errors of this validator with the given message. Paths,
   * codes and arguments are kept.
   *
   * <pre>{@code
   * Validator<String> NAME = NOT_BLANK.withMessage("Please enter your name");
   * }</pre>
   *
   * @param message the default error message
   * @param <U> the type validated by the returned validator; inferred from the context, e.g. {@code
   *     Validator<String> NAME = notBlank().withMessage("...")}
   * @return a validator that reports its errors with the given message
   * @throws NullPointerException if {@code message} is {@code null}
   */
  default <U extends T> Validator<U> withMessage(String message) {
    Objects.requireNonNull(message, "message must not be null");
    return value ->
        Validators.mapErrors(
            Validators.run(this, value),
            error -> new ValidationError(error.path(), error.code(), message, error.args()));
  }

  /**
   * Returns a validator that inverts the result of this validator. If this validator returns a
   * valid result, the inverted validator returns an invalid result with the code {@link
   * ValidationError#DEFAULT_CODE} and the message {@code "Inverted validation failed"}. If this
   * validator returns an invalid result, the inverted validator returns a valid result.
   *
   * <p>The default message is deliberately generic and does not contain the value. Set a meaningful
   * code and message with {@link #withCode(String)} and {@link #withMessage(String)}:
   *
   * <pre>{@code
   * Validator<String> NOT_ADMIN = IS_ADMIN.invert().withCode("role.admin").withMessage("must not be admin");
   * }</pre>
   *
   * @param <U> the type validated by the returned validator; inferred from the context, e.g. {@code
   *     Validator<String> NAME = notBlank().withMessage("...")}
   * @return the inverted validator
   */
  default <U extends T> Validator<U> invert() {
    return value ->
        Validators.run(this, value).isValid()
            ? ValidationResult.invalid("Inverted validation failed")
            : ValidationResult.valid();
  }
}
