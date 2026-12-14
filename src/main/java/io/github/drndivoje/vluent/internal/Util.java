package io.github.drndivoje.vluent.internal;

import io.github.drndivoje.vluent.api.Validator;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

/** Internal utility methods. Not part of the public API. */
public final class Util {

  private Util() {
    // do nothing
  }

  /**
   * Creates a validator instance using its no-argument constructor.
   *
   * @param validatorClass the validator implementation class
   * @param <T> the type of the value validated by the validator
   * @return a new validator instance
   * @throws IllegalStateException if the class has no public no-argument constructor or cannot be
   *     instantiated
   */
  public static <T> Validator<T> createValidatorInstance(
      Class<? extends Validator> validatorClass) {
    Constructor<?>[] constructors = validatorClass.getConstructors();
    for (Constructor<?> constructor : constructors) {
      if (constructor.getParameterCount() == 0) {
        try {
          return (Validator<T>) constructor.newInstance();
        } catch (InstantiationException e) {
          throw new IllegalStateException(
              "Cannot create validator instance from " + validatorClass.getCanonicalName(), e);
        } catch (IllegalAccessException e) {
          throw new IllegalStateException(
              "Cannot access constructor of validator class " + validatorClass.getCanonicalName(),
              e);
        } catch (InvocationTargetException e) {
          throw new IllegalStateException(
              "Failed to create validator instance of " + validatorClass.getCanonicalName(), e);
        }
      }
    }
    throw new IllegalStateException(
        "Could not find default constructor for " + validatorClass.getCanonicalName());
  }
}
