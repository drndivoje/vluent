package io.github.drndivoje.vluent.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.testng.annotations.Test;

public class ValidationResultTest {

  @Test
  public void shouldCreateValidResult() {
    assertThat(ValidationResult.valid().isValid()).isTrue();
    assertThat(ValidationResult.valid().getErrors()).isEmpty();
    assertThat(ValidationResult.valid().getMessages()).isEmpty();
  }

  @Test
  public void shouldCreateInvalidResultWithDefaultCode() {
    ValidationResult result = ValidationResult.invalid("error");
    assertThat(result.isValid()).isFalse();
    assertThat(result.getErrors())
        .containsExactly(new ValidationError("", ValidationError.DEFAULT_CODE, "error", null));
    assertThat(result.getMessages()).containsExactly("error");
  }

  @Test
  public void shouldCreateInvalidResultWithCodeAndArguments() {
    ValidationResult result = ValidationResult.invalid("age.min", "must be at least 18", 18);
    assertThat(result.getErrors())
        .containsExactly(new ValidationError("", "age.min", "must be at least 18", List.of(18)));
  }

  @Test
  public void shouldPlaceErrorsAtPath() {
    ValidationResult result = ValidationResult.invalid("date.order", "wrong order").at("endDate");
    assertThat(result.getErrors()).extracting(ValidationError::path).containsExactly("endDate");
    assertThat(ValidationResult.valid().at("endDate").isValid()).isTrue();
  }

  @Test
  public void shouldCombinePaths() {
    ValidationError error = new ValidationError("zipCode", "c", "m", null);
    assertThat(error.under("address").path()).isEqualTo("address.zipCode");
    assertThat(error.under("").path()).isEqualTo("zipCode");
    assertThat(new ValidationError("[2]", "c", "m", null).under("emails").path())
        .isEqualTo("emails[2]");
    assertThat(new ValidationError("", "c", "m", null).under("name").path()).isEqualTo("name");
  }

  @Test
  public void shouldNotAllowModifyingErrors() {
    ValidationResult result = ValidationResult.invalid("error");
    assertThatThrownBy(() -> result.getErrors().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> ValidationResult.valid().getErrors().add(null))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> result.getErrors().get(0).args().add("x"))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void shouldCopyErrorList() {
    List<ValidationError> errors =
        new ArrayList<>(List.of(new ValidationError("a", "c", "first", null)));
    ValidationResult result = ValidationResult.of(errors);
    errors.clear();
    assertThat(result.getMessages()).containsExactly("first");
    assertThat(ValidationResult.of(List.of()).isValid()).isTrue();
  }

  @Test
  public void shouldRequireCodeAndMessage() {
    assertThatThrownBy(() -> new ValidationError("", null, "m", null))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> ValidationResult.invalid(null))
        .isInstanceOf(NullPointerException.class);
  }
}
