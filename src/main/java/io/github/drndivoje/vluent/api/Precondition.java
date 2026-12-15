package io.github.drndivoje.vluent.api;

import java.util.function.Supplier;

/**
 * A condition that decides whether a conditional validation step is executed.
 *
 * <p>A precondition is added to a validation chain with {@link
 * Vluent.ChainedValidator#when(Precondition)}. Because it is a functional interface, it is usually
 * written as a lambda:
 *
 * <pre>{@code
 * Vluent.createValidation()
 *     .when(() -> user.isEmployed())
 *     .then("employer", user.employer(), NOT_BLANK)
 *     .validate();
 * }</pre>
 *
 * <p>Preconditions can be combined with {@link #and(Precondition)}, {@link #or(Precondition)} and
 * {@link #not()}.
 *
 * <p>A precondition is evaluated when the chain is validated, and it may be evaluated more than
 * once, e.g. once per element of a collection. It should therefore be fast and free of side
 * effects.
 *
 * @deprecated Part of the per-object chain API. With {@link Vluent#validator(Class)}, conditions
 *     are {@link java.util.function.Predicate}s on the validated object, see {@link
 *     ValidatorBuilder#when}.
 */
@Deprecated(since = "0.0.6", forRemoval = true)
public interface Precondition extends Supplier<Boolean> {

  /**
   * Returns a precondition that is satisfied only if both this precondition and {@code other} are
   * satisfied. The evaluation is short-circuiting: {@code other} is not evaluated if this
   * precondition is not satisfied.
   *
   * @param other the precondition to combine with this one
   * @return a precondition representing the logical AND of this precondition and {@code other}
   */
  default Precondition and(Precondition other) {
    return () -> this.get() && other.get();
  }

  /**
   * Returns a precondition that is satisfied if this precondition or {@code other} is satisfied.
   * The evaluation is short-circuiting: {@code other} is not evaluated if this precondition is
   * satisfied.
   *
   * @param other the precondition to combine with this one
   * @return a precondition representing the logical OR of this precondition and {@code other}
   */
  default Precondition or(Precondition other) {
    return () -> this.get() || other.get();
  }

  /**
   * Returns a precondition that is satisfied if and only if this precondition is not satisfied.
   *
   * @return a precondition representing the logical negation of this precondition
   */
  default Precondition not() {
    return () -> !this.get();
  }
}
