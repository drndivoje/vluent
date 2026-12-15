package io.github.drndivoje.vluent.api;

import java.lang.System.Logger.Level;
import org.springframework.beans.InvalidPropertyException;
import org.springframework.validation.Errors;

/**
 * An adapter that exposes a Vluent {@link Validator} as a Spring {@link
 * org.springframework.validation.Validator}. It can be registered on a {@code WebDataBinder}, e.g.
 * in an {@code @InitBinder} method, so that the Vluent validator is executed for {@code @Valid}
 * arguments:
 *
 * <pre>{@code
 * @InitBinder("user")
 * void initBinder(WebDataBinder binder) {
 *   binder.addValidators(new VluentSpringValidator<>(User.class, new UserValidator()));
 * }
 * }</pre>
 *
 * <p>Each {@link ValidationError} is reported with its code, arguments and message:
 *
 * <ul>
 *   <li>an error with a path is reported as a field error ({@link Errors#rejectValue(String,
 *       String, Object[], String)});
 *   <li>an error without a path is reported as an object error ({@link Errors#reject(String,
 *       Object[], String)});
 *   <li>an error whose path does not exist on the validated object is reported as an object error,
 *       with the path in front of the message, and a warning is logged.
 * </ul>
 *
 * <p>Spring is an optional dependency. It is only needed when this class is used.
 *
 * @param <T> the type of the validated object
 */
public final class VluentSpringValidator<T> implements org.springframework.validation.Validator {

  private static final System.Logger LOG = System.getLogger(VluentSpringValidator.class.getName());

  private final Class<T> type;
  private final Validator<T> validator;

  /**
   * Creates an adapter for the given type and validator.
   *
   * @param type the type of the validated object; the adapter supports this type and its subtypes
   * @param validator the Vluent validator to execute
   */
  public VluentSpringValidator(Class<T> type, Validator<T> validator) {
    this.type = type;
    this.validator = validator;
  }

  @Override
  public boolean supports(Class<?> clazz) {
    return type.isAssignableFrom(clazz);
  }

  @Override
  public void validate(Object target, Errors errors) {
    ValidationResult result = validator.validate(type.cast(target));
    for (ValidationError error : result.getErrors()) {
      Object[] args = error.args().toArray();
      if (error.path().isEmpty()) {
        errors.reject(error.code(), args, error.message());
        continue;
      }
      try {
        errors.rejectValue(error.path(), error.code(), args, error.message());
      } catch (InvalidPropertyException e) {
        LOG.log(
            Level.WARNING,
            "Vluent error path ''{0}'' does not exist on {1}; it is reported as an object error",
            error.path(),
            target.getClass().getName());
        errors.reject(error.code(), args, error.path() + ": " + error.message());
      }
    }
  }
}
