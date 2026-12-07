package io.github.drndivoje.vluent.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.testng.annotations.Test;

public class VluentSpringValidatorTest {

  public record Address(String zipCode) {}

  public record Person(String name, LocalDate birthDate, Address address) {}

  private static final Validator<LocalDate> LEGAL_AGE =
      birthDate ->
          birthDate.isBefore(LocalDate.now().minusYears(18))
              ? ValidationResult.valid()
              : ValidationResult.invalid("age.min", "must be at least 18 years old", 18);

  private static final Validator<Person> PERSON =
      person ->
          Vluent.createValidation()
              .on("birthDate", person.birthDate(), LEGAL_AGE)
              .on(
                  "address",
                  person.address(),
                  address -> ValidationResult.invalid("zip.de", "must have 5 digits").at("zipCode"))
              .validate();

  private static Person person(LocalDate birthDate) {
    return new Person("Bob", birthDate, new Address("123"));
  }

  @Test
  public void shouldSupportValidatedTypeOnly() {
    VluentSpringValidator<Person> validator = new VluentSpringValidator<>(Person.class, PERSON);
    assertThat(validator.supports(Person.class)).isTrue();
    assertThat(validator.supports(String.class)).isFalse();
  }

  @Test
  public void shouldNotRejectValidObject() {
    Person person = person(LocalDate.of(1960, 3, 3));
    Errors errors = new BeanPropertyBindingResult(person, "person");

    new VluentSpringValidator<>(Person.class, p -> ValidationResult.valid())
        .validate(person, errors);

    assertThat(errors.hasErrors()).isFalse();
  }

  @Test
  public void shouldReportFieldErrorsWithCodeArgumentsAndNestedPath() {
    Person person = person(LocalDate.now());
    Errors errors = new BeanPropertyBindingResult(person, "person");

    new VluentSpringValidator<>(Person.class, PERSON).validate(person, errors);

    FieldError birthDate = errors.getFieldError("birthDate");
    assertThat(birthDate.getCodes()).contains("age.min.person.birthDate", "age.min");
    assertThat(birthDate.getArguments()).containsExactly(18);
    assertThat(birthDate.getDefaultMessage()).isEqualTo("must be at least 18 years old");
    assertThat(birthDate.getRejectedValue()).isEqualTo(person.birthDate());

    FieldError zipCode = errors.getFieldError("address.zipCode");
    assertThat(zipCode.getCodes()).contains("zip.de.person.address.zipCode", "zip.de");
    assertThat(zipCode.getRejectedValue()).isEqualTo("123");
  }

  @Test
  public void shouldReportErrorWithoutPathAsObjectError() {
    Person person = person(LocalDate.now());
    Errors errors = new BeanPropertyBindingResult(person, "person");

    new VluentSpringValidator<>(Person.class, p -> ValidationResult.invalid("invalid person"))
        .validate(person, errors);

    ObjectError error = errors.getGlobalError();
    assertThat(error.getCodes()).containsExactly("vluent.invalid.person", "vluent.invalid");
    assertThat(error.getDefaultMessage()).isEqualTo("invalid person");
    assertThat(errors.getFieldErrorCount()).isZero();
  }

  @Test
  public void shouldReportUnknownPathAsObjectError() {
    Person person = person(LocalDate.now());
    Errors errors = new BeanPropertyBindingResult(person, "person");

    new VluentSpringValidator<>(
            Person.class, p -> ValidationResult.invalid("code", "message").at("birthDat"))
        .validate(person, errors);

    assertThat(errors.getFieldErrorCount()).isZero();
    assertThat(errors.getGlobalError().getCodes()).containsExactly("code.person", "code");
    assertThat(errors.getGlobalError().getDefaultMessage()).isEqualTo("birthDat: message");
  }
}
