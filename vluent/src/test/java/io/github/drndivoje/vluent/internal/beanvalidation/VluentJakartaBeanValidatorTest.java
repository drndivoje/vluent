package io.github.drndivoje.vluent.internal.beanvalidation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.drndivoje.vluent.api.ValidateBeanWith;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.spi.ValidatorInstanceFactory;
import io.github.drndivoje.vluent.spi.ValidatorInstanceFactoryAware;
import java.util.ArrayList;
import java.util.List;
import org.testng.annotations.Test;

public class VluentJakartaBeanValidatorTest {

  public static class NameValidator implements Validator<Named> {
    @Override
    public ValidationResult validate(Named value) {
      return ValidationResult.valid();
    }
  }

  @ValidateBeanWith(NameValidator.class)
  public record Named(String name) {}

  private static ValidateBeanWith annotation() {
    return Named.class.getAnnotation(ValidateBeanWith.class);
  }

  @Test
  public void shouldBeValidatorInstanceFactoryAware() {
    assertThat(new VluentJakartaBeanValidator()).isInstanceOf(ValidatorInstanceFactoryAware.class);
  }

  @Test
  public void shouldCreateValidatorsWithNoArgumentConstructorByDefault() {
    VluentJakartaBeanValidator validator = new VluentJakartaBeanValidator();

    validator.initialize(annotation());

    assertThat(validator.isValid(new Named("x"), null)).isTrue();
  }

  @Test
  public void shouldCreateValidatorsWithGivenFactory() {
    List<Class<?>> requested = new ArrayList<>();
    ValidatorInstanceFactory factory =
        new ValidatorInstanceFactory() {
          @Override
          @SuppressWarnings("unchecked")
          public <T> Validator<T> getInstance(Class<? extends Validator> validatorClass) {
            requested.add(validatorClass);
            return value -> ValidationResult.valid();
          }
        };
    VluentJakartaBeanValidator validator = new VluentJakartaBeanValidator();

    validator.setValidatorInstanceFactory(factory);
    validator.initialize(annotation());

    assertThat(requested).containsExactly(NameValidator.class);
  }

  @Test
  public void shouldRejectFactoryReturningNull() {
    VluentJakartaBeanValidator validator = new VluentJakartaBeanValidator();
    validator.setValidatorInstanceFactory(
        new ValidatorInstanceFactory() {
          @Override
          public <T> Validator<T> getInstance(Class<? extends Validator> validatorClass) {
            return null;
          }
        });

    assertThatThrownBy(() -> validator.initialize(annotation()))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining(NameValidator.class.getName());
  }
}
