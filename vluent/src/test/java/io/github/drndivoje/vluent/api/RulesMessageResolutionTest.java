package io.github.drndivoje.vluent.api;

import static io.github.drndivoje.vluent.api.Rules.notBlank;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import java.util.Locale;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import org.testng.annotations.Test;

/** Vluent's built-in rules use the Bean Validation codes, so both resolve the same messages. */
public class RulesMessageResolutionTest {

  public record Annotated(@NotBlank String name) {}

  public record Plain(String name) {}

  @Test
  public void vluentAndBeanValidationErrorsShouldResolveSameMessageKey() {
    StaticMessageSource messages = new StaticMessageSource();
    messages.addMessage("NotBlank", Locale.ENGLISH, "Please fill in this field");

    Errors beanValidationErrors = new BeanPropertyBindingResult(new Annotated(" "), "annotated");
    try (ValidatorFactory factory =
        Validation.byDefaultProvider()
            .configure()
            .messageInterpolator(new ParameterMessageInterpolator())
            .buildValidatorFactory()) {
      new SpringValidatorAdapter(factory.getValidator())
          .validate(new Annotated(" "), beanValidationErrors);
    }

    Errors vluentErrors = new BeanPropertyBindingResult(new Plain(" "), "plain");
    new VluentSpringValidator<>(
            Plain.class,
            Vluent.validator(Plain.class).field("name", Plain::name, notBlank()).build())
        .validate(new Plain(" "), vluentErrors);

    assertThat(messages.getMessage(beanValidationErrors.getFieldError("name"), Locale.ENGLISH))
        .isEqualTo("Please fill in this field");
    assertThat(messages.getMessage(vluentErrors.getFieldError("name"), Locale.ENGLISH))
        .isEqualTo("Please fill in this field");
  }
}
