package io.github.drndivoje.vluent.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.testng.annotations.Test;

public class ValidationResultTest {

  @Test
  public void shouldNotAllowModifyingSuccessErrors() {
    assertThatThrownBy(() -> ValidationResult.SUCCESS.getErrors().add("error"))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThat(ValidationResult.SUCCESS.isSuccess()).isTrue();
    assertThat(ValidationResult.SUCCESS.getErrors()).isEmpty();
  }

  @Test
  public void shouldNotAllowModifyingErrors() {
    ValidationResult result = ValidationResult.createError("error");
    assertThatThrownBy(() -> result.getErrors().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThat(result.getErrors()).containsExactly("error");
  }

  @Test
  public void shouldCopyErrorList() {
    List<String> errors = new ArrayList<>(List.of("first"));
    ValidationResult result = ValidationResult.createError(errors);
    errors.add("second");
    errors.clear();
    assertThat(result.isSuccess()).isFalse();
    assertThat(result.getErrors()).containsExactly("first");
  }

  @Test
  public void shouldAllowNullMessage() {
    ValidationResult result = ValidationResult.createError((String) null);
    assertThat(result.isSuccess()).isFalse();
    assertThat(result.getErrors()).containsExactly((String) null);
  }

  @Test
  public void shouldReportExceptionWithoutMessageAsError() {
    ValidationResult result =
        Vluent.createValidation()
            .on(
                "value",
                value -> {
                  throw new IllegalStateException();
                })
            .validate();
    assertThat(result.isSuccess()).isFalse();
  }
}
