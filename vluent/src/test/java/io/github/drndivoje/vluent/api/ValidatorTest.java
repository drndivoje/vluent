package io.github.drndivoje.vluent.api;

import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.testng.annotations.Test;

public class ValidatorTest {

  static final Validator<String> NOT_BLANK =
      s -> s != null && !s.isBlank() ? valid() : invalid("required", "must not be blank");

  static final Validator<String> DIGITS =
      s -> s != null && s.matches("\\d+") ? valid() : invalid("digits", "must contain only digits");

  @Test
  public void andShouldCollectErrorsOfBothValidators() {
    Validator<String> validator = NOT_BLANK.and(DIGITS);

    assertThat(validator.validate(" ").getErrors())
        .extracting(ValidationError::code)
        .containsExactly("required", "digits");
    assertThat(validator.validate("123").isValid()).isTrue();
  }

  @Test
  public void andThenShouldStopAtFirstFailure() {
    AtomicInteger calls = new AtomicInteger();
    Validator<String> counting =
        s -> {
          calls.incrementAndGet();
          return DIGITS.validate(s);
        };
    Validator<String> validator = NOT_BLANK.andThen(counting);

    assertThat(validator.validate(" ").getErrors())
        .extracting(ValidationError::code)
        .containsExactly("required");
    assertThat(calls).hasValue(0);

    assertThat(validator.validate("abc").getErrors())
        .extracting(ValidationError::code)
        .containsExactly("digits");
    assertThat(calls).hasValue(1);
  }

  @Test
  public void andShouldAcceptValidatorOfSuperType() {
    Validator<Object> notNull = o -> o != null ? valid() : invalid("null", "must not be null");

    assertThat(NOT_BLANK.and(notNull).validate(null).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("required", "null");
    assertThat(NOT_BLANK.andThen(notNull).validate(null).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("required");
  }

  @Test
  public void withCodeShouldReplaceCodeOnly() {
    Validator<String> validator =
        ((Validator<String>) s -> invalid("old", "message", 1).at("field")).withCode("new");

    assertThat(validator.validate("x").getErrors())
        .containsExactly(new ValidationError("field", "new", "message", List.of(1)));
  }

  @Test
  public void withMessageShouldReplaceMessageOnly() {
    Validator<String> validator =
        ((Validator<String>) s -> invalid("code", "old", 1).at("field")).withMessage("new");

    assertThat(validator.validate("x").getErrors())
        .containsExactly(new ValidationError("field", "code", "new", List.of(1)));
  }

  @Test
  public void withCodeAndMessageShouldKeepValidResult() {
    assertThat(NOT_BLANK.withCode("c").withMessage("m").validate("x").isValid()).isTrue();
  }

  @Test
  public void invertShouldNotExposeValue() {
    Validator<String> validator = NOT_BLANK.invert();

    assertThat(validator.validate("secret").getErrors())
        .containsExactly(
            new ValidationError(
                "", ValidationError.DEFAULT_CODE, "Inverted validation failed", null));
    assertThat(validator.validate(" ").isValid()).isTrue();
  }

  @Test
  public void invertShouldBeCustomizable() {
    Validator<String> validator = NOT_BLANK.invert().withCode("blank").withMessage("must be blank");

    assertThat(validator.validate("x").getErrors())
        .containsExactly(new ValidationError("", "blank", "must be blank", null));
  }

  @Test
  public void compositionShouldRejectNullArguments() {
    assertThatThrownBy(() -> NOT_BLANK.and(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> NOT_BLANK.andThen(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> NOT_BLANK.withCode(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> NOT_BLANK.withMessage(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  public void compositionShouldFailIfValidatorReturnsNull() {
    Validator<String> broken = s -> null;

    assertThatThrownBy(() -> broken.and(NOT_BLANK).validate("x"))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("returned null");
  }
}
