package io.github.drndivoje.vluent.example;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.drndivoje.vluent.api.ValidateBeanWith;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Vluent;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

public class HibernateValidatorTest {

  @ValidateBeanWith(TestObjectValidator.class)
  public record TestObject(String firstName, LocalDate birthdate) {}

  public static class TestObjectValidator
      implements io.github.drndivoje.vluent.api.Validator<TestObject> {

    @Override
    public ValidationResult validate(TestObject value) {
      return value.firstName().startsWith("A")
          ? ValidationResult.valid()
          : ValidationResult.invalid("name.a", "Does not start with A").at("firstName");
    }
  }

  public record Item(String sku) {}

  @ValidateBeanWith(OrderValidator.class)
  public record Order(String note, List<Item> items, List<String> tags) {}

  public static class OrderValidator implements io.github.drndivoje.vluent.api.Validator<Order> {

    private static final io.github.drndivoje.vluent.api.Validator<Item> SKU =
        item ->
            item.sku().isBlank()
                ? ValidationResult.invalid("sku", "must not be blank").at("sku")
                : ValidationResult.valid();

    private static final io.github.drndivoje.vluent.api.Validator<String> TAG =
        tag ->
            tag.isBlank()
                ? ValidationResult.invalid("tag", "must not be blank")
                : ValidationResult.valid();

    @Override
    public ValidationResult validate(Order order) {
      return Vluent.createValidation()
          .on("note", order.note(), note -> ValidationResult.invalid("note", note))
          .onEach("items", order.items(), SKU)
          .onEach("tags", order.tags(), TAG)
          .on(order, o -> ValidationResult.invalid("order", "invalid order"))
          .validate();
    }
  }

  private Validator validator;

  @BeforeClass
  public void setUp() {
    try (ValidatorFactory factory =
        Validation.byDefaultProvider()
            .configure()
            .messageInterpolator(new ParameterMessageInterpolator())
            .buildValidatorFactory()) {
      validator = factory.getValidator();
    }
  }

  @Test
  public void shouldReportViolationUnderPath() {
    Set<ConstraintViolation<TestObject>> violations =
        validator.validate(new TestObject("John", LocalDate.now().minusYears(15)));
    assertThat(violations).hasSize(1);
    ConstraintViolation<TestObject> violation = violations.iterator().next();
    assertThat(violation.getPropertyPath().toString()).isEqualTo("firstName");
    assertThat(violation.getMessage()).isEqualTo("Does not start with A");

    assertThat(validator.validate(new TestObject("Albert", LocalDate.now().minusYears(20))))
        .isEmpty();
  }

  @Test
  public void shouldReportIndexedPathsAndEscapeMessages() {
    Order order =
        new Order("{min} ${1+1} \\", List.of(new Item("a"), new Item(" ")), List.of("x", " "));

    Set<ConstraintViolation<Order>> violations = validator.validate(order);

    assertThat(violations)
        .extracting(v -> v.getPropertyPath().toString(), ConstraintViolation::getMessage)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("note", "{min} ${1+1} \\"),
            org.assertj.core.groups.Tuple.tuple("items[1].sku", "must not be blank"),
            org.assertj.core.groups.Tuple.tuple("tags[1]", "must not be blank"),
            org.assertj.core.groups.Tuple.tuple("", "invalid order"));
  }
}
