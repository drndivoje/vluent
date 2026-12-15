package io.github.drndivoje.vluent.api;

import java.util.Objects;

/**
 * Exposes a validator as a class with a public no-argument constructor. Use it where a validator
 * class, not an instance, is required, e.g. in {@link ValidateBeanWith}:
 *
 * <pre>{@code
 * public class AddressValidator extends DelegatingValidator<Address> {
 *   static final Validator<Address> RULES =
 *       Vluent.validator(Address.class)
 *           .field("zipCode", Address::zipCode, ZIP_CODE)
 *           .build();
 *
 *   public AddressValidator() {
 *     super(RULES);
 *   }
 * }
 *
 * @ValidateBeanWith(AddressValidator.class)
 * public record Address(String street, String zipCode) {}
 * }</pre>
 *
 * @param <T> the type of the validated object
 */
public abstract class DelegatingValidator<T> implements Validator<T> {

  private final Validator<? super T> delegate;

  /**
   * Creates a validator that delegates to the given validator.
   *
   * @param delegate the validator to delegate to
   * @throws NullPointerException if {@code delegate} is {@code null}
   */
  protected DelegatingValidator(Validator<? super T> delegate) {
    this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
  }

  @Override
  public final ValidationResult validate(T value) {
    return delegate.validate(value);
  }
}
