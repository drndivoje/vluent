package io.github.drndivoje.vluent.api;

import io.github.drndivoje.vluent.internal.Validators;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Builds a reusable {@link Validator} for objects of type {@code T}. Create one with {@link
 * Vluent#validator(Class)}:
 *
 * <pre>{@code
 * static final Validator<User> USER =
 *     Vluent.validator(User.class)
 *         .field("name", User::name, NOT_BLANK)
 *         .each("emails", User::emails, EMAIL)
 *         .field("address", User::address, ADDRESS)
 *         .when(User::isSelfEmployed, rules -> rules
 *             .field("income", User::income, MIN_INCOME))
 *         .rule(END_AFTER_START)
 *         .build();
 *
 * ValidationResult result = USER.validate(user);
 * }</pre>
 *
 * <p>Rules are executed in the order in which they were added, and the result contains the errors
 * of all of them. Property values are read through the given functions each time the validator
 * runs, so no reflection is involved.
 *
 * <p>A builder is mutable and not thread-safe. The validator returned by {@link #build()} is
 * immutable and thread-safe, and is meant to be created once and kept, e.g. in a {@code static
 * final} field.
 *
 * @param <T> the type of the validated object
 */
public final class ValidatorBuilder<T> {

  private final List<Validator<? super T>> rules = new ArrayList<>();

  ValidatorBuilder() {}

  /**
   * Adds a rule that validates a property and reports its errors under the given path. If the
   * validator reports errors with their own paths, e.g. a nested validator, the paths are combined:
   * {@code zipCode} under {@code address} becomes {@code address.zipCode}.
   *
   * <pre>{@code
   * .field("birthDate", User::birthDate, LEGAL_AGE)
   * }</pre>
   *
   * @param path the property path, e.g. {@code birthDate}; an empty path reports the errors on the
   *     validated object itself
   * @param extractor the function that reads the property, usually a method reference
   * @param validator the validator to apply to the property value; it receives {@code null} if the
   *     property is {@code null}
   * @param <V> the type of the property
   * @return this builder
   */
  public <V> ValidatorBuilder<T> field(
      String path, Function<? super T, ? extends V> extractor, Validator<? super V> validator) {
    rules.add(
        Validators.property(
            requirePath(path),
            requireNonNull(extractor, "extractor"),
            requireNonNull(validator, "validator")));
    return this;
  }

  /**
   * Adds a rule that validates each element of a collection property. Errors of {@link List}
   * elements are reported under {@code path[index]}, e.g. {@code emails[1]}. Errors of elements of
   * other collections, such as a {@link java.util.Set}, are reported under {@code path}, because
   * their iteration order is not meaningful. A {@code null} collection is treated as empty.
   *
   * <pre>{@code
   * .each("emails", User::emails, EMAIL)
   * }</pre>
   *
   * @param path the property path of the collection, e.g. {@code emails}
   * @param extractor the function that reads the collection, usually a method reference
   * @param validator the validator to apply to each element
   * @param <V> the type of the elements
   * @return this builder
   */
  public <V> ValidatorBuilder<T> each(
      String path,
      Function<? super T, ? extends Collection<? extends V>> extractor,
      Validator<? super V> validator) {
    rules.add(
        Validators.each(
            requirePath(path),
            requireNonNull(extractor, "extractor"),
            requireNonNull(validator, "validator")));
    return this;
  }

  /**
   * Adds a rule that validates the whole object. Use it for cross-field rules; such a rule can
   * report its error on one property with {@link ValidationResult#at(String)}:
   *
   * <pre>{@code
   * .rule(booking -> booking.end().isAfter(booking.start())
   *     ? ValidationResult.valid()
   *     : ValidationResult.invalid("date.order", "must be after the start date").at("end"))
   * }</pre>
   *
   * @param validator the validator to apply to the object
   * @return this builder
   */
  public ValidatorBuilder<T> rule(Validator<? super T> validator) {
    rules.add(requireNonNull(validator, "validator"));
    return this;
  }

  /**
   * Adds rules that are executed only if the condition is true for the validated object. The rules
   * are defined in a block, so it is clear which rules the condition covers. Blocks can be nested.
   *
   * <pre>{@code
   * .when(User::isSelfEmployed, rules -> rules
   *     .field("income", User::income, MIN_INCOME)
   *     .field("taxId", User::taxId, NOT_BLANK))
   * }</pre>
   *
   * <p>Conditions are {@link Predicate}s, so they can be combined with {@link
   * Predicate#and(Predicate)}, {@link Predicate#or(Predicate)} and {@link Predicate#negate()}. A
   * condition is evaluated each time the validator runs.
   *
   * @param condition the condition that must be true for the rules to be executed
   * @param rules the block that adds the conditional rules to the given builder
   * @return this builder
   */
  public ValidatorBuilder<T> when(
      Predicate<? super T> condition, Consumer<? super ValidatorBuilder<T>> rules) {
    requireNonNull(condition, "condition");
    requireNonNull(rules, "rules");
    ValidatorBuilder<T> block = new ValidatorBuilder<>();
    rules.accept(block);
    this.rules.add(Validators.conditional(condition, block.build()));
    return this;
  }

  /**
   * Creates the validator. Rules added to this builder afterwards do not affect it.
   *
   * <p>The returned validator treats a {@code null} object as valid, following the Bean Validation
   * convention. This lets it be used for optional nested properties. Exceptions thrown by property
   * functions or validators are not caught.
   *
   * @return an immutable, thread-safe validator
   */
  public Validator<T> build() {
    return Validators.all(rules);
  }

  private static String requirePath(String path) {
    return requireNonNull(path, "path");
  }

  private static <X> X requireNonNull(X value, String name) {
    return Objects.requireNonNull(value, () -> name + " must not be null");
  }
}
