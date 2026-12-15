package io.github.drndivoje.vluent.internal;

import static java.util.Collections.emptyList;

import io.github.drndivoje.vluent.api.ValidateWith;
import io.github.drndivoje.vluent.api.Validator;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public final class AnnotationResolution {

  private AnnotationResolution() {}

  public static <T> List<Validator<T>> resolveValidateWithAnnotation(Field field) {

    ValidateWith validateWithAnnotation = field.getAnnotation(ValidateWith.class);
    if (validateWithAnnotation == null) {
      return emptyList();
    }
    Class<? extends Validator>[] validatorClasses = validateWithAnnotation.value();
    List<Validator<T>> validators = new ArrayList<>(validatorClasses.length);
    for (Class<? extends Validator> validatorClass : validatorClasses) {
      validators.add(Util.createValidatorInstance(validatorClass));
    }
    return validators;
  }
}
