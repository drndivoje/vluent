package io.github.drndivoje.vluent.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.example.InvalidConstructorValidator;
import io.github.drndivoje.vluent.example.PrivateConstructorValidator;
import org.testng.annotations.Test;

public class UtilTest {

  public static class ValidValidator implements Validator<String> {
    @Override
    public ValidationResult validate(String value) {
      return ValidationResult.valid();
    }
  }

  @Test
  public void shouldCreateValidatorWithNoArgumentConstructor() {
    assertThat(Util.<String>createValidatorInstance(ValidValidator.class))
        .isInstanceOf(ValidValidator.class);
  }

  @Test
  public void shouldThrowIllegalStateExceptionWhenConstructorThrowsException() {
    assertThatThrownBy(() -> Util.createValidatorInstance(InvalidConstructorValidator.class))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(
            "Failed to create validator instance of "
                + InvalidConstructorValidator.class.getName());
  }

  @Test
  public void shouldThrowIllegalStateExceptionWhenConstructorIsPrivate() {
    assertThatThrownBy(() -> Util.createValidatorInstance(PrivateConstructorValidator.class))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(
            "Could not find default constructor for "
                + PrivateConstructorValidator.class.getName());
  }
}
