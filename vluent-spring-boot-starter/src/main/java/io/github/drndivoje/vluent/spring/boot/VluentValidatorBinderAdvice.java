package io.github.drndivoje.vluent.spring.boot;

import java.util.List;
import org.springframework.core.ResolvableType;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

/**
 * Adds the matching Vluent validators to every data binder, so that they run for {@code @Valid}
 * arguments (e.g. {@code @RequestBody @Valid User user}) next to Bean Validation.
 *
 * <p>The global validator of Spring MVC is not replaced, so Bean Validation annotations keep
 * working. Errors of both are reported in the same {@link org.springframework.validation.Errors}.
 */
@ControllerAdvice
public class VluentValidatorBinderAdvice {

  private final VluentValidatorRegistry registry;

  /**
   * Creates the advice.
   *
   * @param registry the registry of the Vluent validator beans
   */
  public VluentValidatorBinderAdvice(VluentValidatorRegistry registry) {
    this.registry = registry;
  }

  /**
   * Adds the Vluent validators that apply to the binder's target.
   *
   * @param binder the data binder
   */
  @InitBinder
  public void addVluentValidators(WebDataBinder binder) {
    Class<?> targetClass = targetClass(binder);
    if (targetClass == null) {
      return;
    }
    List<org.springframework.validation.Validator> validators =
        registry.springValidatorsFor(targetClass);
    if (!validators.isEmpty()) {
      binder.addValidators(validators.toArray(org.springframework.validation.Validator[]::new));
    }
  }

  // With constructor binding (e.g. records bound from form data), the target is created after the
  // @InitBinder methods have run; only its type is known at this point.
  private static Class<?> targetClass(WebDataBinder binder) {
    Object target = binder.getTarget();
    if (target != null) {
      return target.getClass();
    }
    ResolvableType targetType = binder.getTargetType();
    return targetType != null ? targetType.resolve() : null;
  }
}
