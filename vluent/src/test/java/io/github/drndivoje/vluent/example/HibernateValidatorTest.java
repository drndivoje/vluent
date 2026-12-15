package io.github.drndivoje.vluent.example;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.drndivoje.vluent.api.DelegatingValidator;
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

  @ValidateBeanWith(BookingValidator.class)
  public record Booking(String reference, LocalDate start, LocalDate end) {}

  public static class BookingValidator extends DelegatingValidator<Booking> {
    static final io.github.drndivoje.vluent.api.Validator<Booking> RULES =
        Vluent.validator(Booking.class)
            .field(
                "reference",
                Booking::reference,
                ref ->
                    ref != null && !ref.isBlank()
                        ? ValidationResult.valid()
                        : ValidationResult.invalid("required", "must not be blank"))
            .rule(
                b ->
                    b.end().isAfter(b.start())
                        ? ValidationResult.valid()
                        : ValidationResult.invalid("date.order", "must be after the start date")
                            .at("end"))
            .build();

    public BookingValidator() {
      super(RULES);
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

    private static final io.github.drndivoje.vluent.api.Validator<Order> RULES =
        Vluent.validator(Order.class)
            .field("note", Order::note, note -> ValidationResult.invalid("note", note))
            .each("items", Order::items, SKU)
            .each("tags", Order::tags, TAG)
            .rule(o -> ValidationResult.invalid("order", "invalid order"))
            .build();

    @Override
    public ValidationResult validate(Order order) {
      return RULES.validate(order);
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

  @Test
  public void shouldRunTypedValidatorThroughDelegatingValidator() {
    Booking booking = new Booking(" ", LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 1));

    Set<ConstraintViolation<Booking>> violations = validator.validate(booking);

    assertThat(violations)
        .extracting(v -> v.getPropertyPath().toString(), ConstraintViolation::getMessage)
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("reference", "must not be blank"),
            org.assertj.core.groups.Tuple.tuple("end", "must be after the start date"));
    assertThat(
            validator.validate(
                new Booking("B-1", LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 2))))
        .isEmpty();
  }
}
