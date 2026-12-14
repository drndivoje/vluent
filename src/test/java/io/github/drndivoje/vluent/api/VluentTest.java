package io.github.drndivoje.vluent.api;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.drndivoje.vluent.example.EqualStringValidator;
import io.github.drndivoje.vluent.example.OlderThen18Validator;
import io.github.drndivoje.vluent.example.User;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import org.testng.annotations.Test;

public class VluentTest {

  @Test
  public void shouldEmptyValidationPass() {
    ValidationResult validationResult = Vluent.createValidation().validate();
    assertThat(validationResult.isValid()).isTrue();
  }

  @Test
  public void shouldCreateVluentInstance() {
    assertThat(Vluent.createValidation()).isNotNull();
  }

  @Test
  public void shouldExecuteSimpleValidation() {
    ValidationResult validationResult =
        Vluent.createValidation().on(true, value -> ValidationResult.valid()).validate();
    assertThat(validationResult.isValid()).isTrue();
  }

  @Test
  public void shouldExecuteValidationWithPrecondition() {
    ValidationResult validationResult1 =
        Vluent.createValidation()
            .when(() -> true)
            .then("AString", new EqualStringValidator("aSrtring"))
            .validate();
    assertThat(validationResult1.isValid()).isFalse();
    assertThat(validationResult1.getMessages()).containsExactly("AString!=aSrtring");
  }

  @Test
  public void shouldExecuteMultiplePreconditions() {}

  @Test
  public void shouldValidateWithComplexPreconditions() {
    User user = new User("Bob", LocalDate.of(1960, 3, 3), 2303.3, "Street");
    // validate that only users born before 1970 and named Bob must have salary greater then 2000
    Precondition agePrecondition = () -> user.birthday().isBefore(LocalDate.of(1970, 1, 1));
    Precondition namePrecondition = () -> user.name().equals("Bob");
    Validator<Double> salaryValidator =
        (value) -> {
          if (value > 2000) {
            return ValidationResult.valid();
          }
          return ValidationResult.invalid("not enough money");
        };
    ValidationResult validationResult =
        Vluent.createValidation()
            .when(agePrecondition.and(namePrecondition))
            .then(user.salary(), salaryValidator)
            .validate();
    assertThat(validationResult.isValid()).isTrue();
    // validate that only users born after 1970 or named Bob must not have salary greater then 2000
    ValidationResult validationResult2 =
        Vluent.createValidation()
            .when(agePrecondition.not().or(namePrecondition))
            .then(user.salary(), salaryValidator.invert())
            .validate();
    assertThat(validationResult2.isValid()).isFalse();
    assertThat(validationResult2.getMessages())
        .containsExactly("Inverted validation failed for value: 2303.3");
  }

  @Test
  public void shouldNotExecuteValidationWithPrecondition() {
    ValidationResult validationResult1 =
        Vluent.createValidation()
            .when(() -> false)
            .then("AString", new EqualStringValidator("aSrtring"))
            .validate();
    assertThat(validationResult1.isValid()).isTrue();
  }

  @Test
  public void shouldValidateSimpleValidationChain() {
    User user = new User("Bob", LocalDate.of(1960, 3, 3), 2303.3, "Street");
    ValidationResult validationResult =
        Vluent.createValidation()
            .on(user.name(), new EqualStringValidator("Bob"))
            .on(user.birthday(), new OlderThen18Validator())
            .on(
                user.salary(),
                (value) -> {
                  if (value > 2000) {
                    return ValidationResult.valid();
                  }
                  return ValidationResult.invalid("poor");
                })
            .validate();

    assertThat(validationResult.isValid()).isTrue();
  }

  @Test
  public void shouldValidateAndConvert() {
    boolean booleanResult =
        Vluent.createValidation()
            .on("AString", new EqualStringValidator("aSrtring"))
            .validateAndConvert(ValidationResult::isValid);
    assertThat(booleanResult).isFalse();
  }

  @Test
  public void shouldValidateCollectionOfValues() {
    ValidationResult booleanResult =
        Vluent.createValidation()
            .onEach(Arrays.asList("one", "one", "1"), new EqualStringValidator("one"))
            .validate();
    assertThat(booleanResult.getMessages()).containsExactly("1!=one");
  }

  @Test
  public void shouldValidateAnnotatedField() {
    ValidUser user = new ValidUser("Bob", LocalDate.of(1960, 3, 3));

    ValidationResult validationResult = Vluent.scan(user).validate();
    assertThat(validationResult.isValid()).isTrue();
  }

  public record ValidUser(
      String name, @ValidateWith(value = OlderThen18Validator.class) LocalDate birthday) {}

  // --- paths and codes ---

  private static final Validator<String> NOT_BLANK =
      s ->
          s != null && !s.isBlank()
              ? ValidationResult.valid()
              : ValidationResult.invalid("required", "must not be blank");

  private record Address(String zipCode, String country) {}

  private record Booking(LocalDate start, LocalDate end) {}

  private static final Validator<Address> ADDRESS =
      address ->
          Vluent.createValidation()
              .on("zipCode", address.zipCode(), NOT_BLANK)
              .when(() -> "DE".equals(address.country()))
              .then(
                  "zipCode",
                  address.zipCode(),
                  zip ->
                      zip != null && zip.matches("\\d{5}")
                          ? ValidationResult.valid()
                          : ValidationResult.invalid("zip.de", "must have 5 digits", 5))
              .validate();

  private static final Validator<Booking> DATES_IN_ORDER =
      booking ->
          booking.end().isAfter(booking.start())
              ? ValidationResult.valid()
              : ValidationResult.invalid("date.order", "must be after the start date").at("end");

  @Test
  public void shouldReportErrorWithoutPath() {
    ValidationResult result = Vluent.createValidation().on("", NOT_BLANK).validate();
    assertThat(result.getErrors())
        .containsExactly(new ValidationError("", "required", "must not be blank", null));
  }

  @Test
  public void shouldReportErrorUnderPath() {
    ValidationResult result = Vluent.createValidation().on("firstName", " ", NOT_BLANK).validate();
    assertThat(result.getErrors())
        .containsExactly(new ValidationError("firstName", "required", "must not be blank", null));
  }

  @Test
  public void shouldCombineNestedPathsAndKeepArguments() {
    ValidationResult result =
        Vluent.createValidation().on("address", new Address("123", "DE"), ADDRESS).validate();
    assertThat(result.getErrors())
        .containsExactly(
            new ValidationError("address.zipCode", "zip.de", "must have 5 digits", List.of(5)));
  }

  @Test
  public void shouldPlaceCrossFieldErrorWithAt() {
    Booking booking = new Booking(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 1));
    ValidationResult result =
        Vluent.createValidation().on("booking", booking, DATES_IN_ORDER).validate();
    assertThat(result.getErrors()).extracting(ValidationError::path).containsExactly("booking.end");
  }

  @Test
  public void shouldIndexListElementsOnly() {
    ValidationResult result =
        Vluent.createValidation()
            .onEach("emails", List.of("a@b.c", " ", "d@e.f"), NOT_BLANK)
            .onEach("roles", new LinkedHashSet<>(List.of(" ")), NOT_BLANK)
            .onEach(List.of(" "), NOT_BLANK)
            .validate();
    assertThat(result.getErrors())
        .extracting(ValidationError::path)
        .containsExactly("emails[1]", "roles", "");
  }

  @Test
  public void shouldIndexNestedListElements() {
    ValidationResult result =
        Vluent.createValidation()
            .onEach(
                "addresses", List.of(new Address("12345", "DE"), new Address("", "AT")), ADDRESS)
            .validate();
    assertThat(result.getErrors())
        .extracting(ValidationError::path)
        .containsExactly("addresses[1].zipCode");
  }

  @Test
  public void shouldApplyPathInConditionalSteps() {
    ValidationResult result =
        Vluent.createValidation()
            .when(() -> true)
            .then("name", "", NOT_BLANK)
            .when(() -> true)
            .thenEach("tags", List.of("", "x"), NOT_BLANK)
            .when(() -> false)
            .then("ignored", "", NOT_BLANK)
            .validate();
    assertThat(result.getErrors())
        .extracting(ValidationError::path)
        .containsExactly("name", "tags[0]");
  }

  @Test
  public void shouldValidateSuppliedValueUnderPath() {
    ValidationResult result =
        Vluent.createValidation().onLazy("name", () -> " ", NOT_BLANK).validate();
    assertThat(result.getErrors()).extracting(ValidationError::path).containsExactly("name");
  }

  @Test
  public void shouldReportScannedFieldUnderFieldName() {
    ValidUser user = new ValidUser("Bob", LocalDate.now());
    ValidationResult result = Vluent.scan(user).validate();
    assertThat(result.getErrors())
        .containsExactly(
            new ValidationError("birthday", ValidationError.DEFAULT_CODE, "too young", null));
  }

  @Test
  public void shouldReportExceptionUnderPath() {
    ValidationResult result =
        Vluent.createValidation()
            .on(
                "name",
                "value",
                (Validator<String>)
                    value -> {
                      throw new IllegalStateException();
                    })
            .validate();
    assertThat(result.getErrors())
        .containsExactly(
            new ValidationError(
                "name", ValidationError.DEFAULT_CODE, IllegalStateException.class.getName(), null));
  }
}
