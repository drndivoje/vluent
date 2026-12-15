package io.github.drndivoje.vluent.spi;

import io.github.drndivoje.vluent.api.Validator;

/**
 * Creates the validator instances that are declared by class, e.g. in {@link
 * io.github.drndivoje.vluent.api.ValidateBeanWith}.
 *
 * <p>This is a service provider interface for framework integrations, not for application code. By
 * default, validators are created with their public no-argument constructor. An integration such as
 * the Vluent Spring Boot starter provides an implementation that takes validators from a dependency
 * injection container, so that they can use injected dependencies.
 *
 * <p>Implementations must be thread-safe.
 *
 * @see ValidatorInstanceFactoryAware
 */
@FunctionalInterface
public interface ValidatorInstanceFactory {

  /**
   * Returns an instance of the given validator class.
   *
   * @param validatorClass the validator class
   * @param <T> the type validated by the validator
   * @return the validator instance, never {@code null}
   * @throws IllegalStateException if no instance can be provided
   */
  <T> Validator<T> getInstance(Class<? extends Validator> validatorClass);
}
