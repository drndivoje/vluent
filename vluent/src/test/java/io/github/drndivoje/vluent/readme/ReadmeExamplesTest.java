package io.github.drndivoje.vluent.readme;

import static io.github.drndivoje.vluent.api.Rules.check;
import static io.github.drndivoje.vluent.api.Rules.email;
import static io.github.drndivoje.vluent.api.Rules.maxLength;
import static io.github.drndivoje.vluent.api.Rules.min;
import static io.github.drndivoje.vluent.api.Rules.notBlank;
import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.Rules.past;
import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.ValidateBeanWith;
import io.github.drndivoje.vluent.api.ValidationError;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.testng.annotations.Test;

/**
 * The code examples of README.md, in compilable form. Keep them in sync: when an example in the
 * README changes, change it here too. The Spring Boot examples are in the starter module.
 */
public class ReadmeExamplesTest {

  // --- domain types used by the examples ---

  @ValidateBeanWith(AddressValidator.class)
  public record Address(@NotBlank String street, String zipCode, @NotBlank String country) {}

  public record LoanApplication(
      String name,
      String email,
      LocalDate birthDate,
      Address address,
      boolean selfEmployed,
      boolean existingCustomer,
      Integer income) {}

  public record User(
      LocalDate birthDate,
      Address address,
      List<String> emails,
      boolean selfEmployed,
      boolean newCustomer,
      Integer income,
      String taxId) {
    boolean isNewCustomer() {
      return newCustomer;
    }
  }

  public record Booking(LocalDate start, LocalDate end) {}

  // --- Quick start, step 1 ---

  static final Validator<LocalDate> LEGAL_AGE =
      birthDate ->
          !birthDate.isAfter(LocalDate.now().minusYears(18))
              ? valid()
              : invalid("age.min", "must be at least 18 years old", 18);

  static final Validator<String> GERMAN_ZIP_CODE =
      check(zip -> zip.matches("\\d{5}"), "zip.de", "German zip code must have 5 digits", 5);

  // --- Quick start, step 2 ---

  static final Validator<Address> ADDRESS =
      Vluent.validator(Address.class)
          .field("street", Address::street, notBlank())
          .when(
              address -> "DE".equals(address.country()),
              rules -> rules.field("zipCode", Address::zipCode, GERMAN_ZIP_CODE))
          .build();

  // --- Intro ---

  static final Predicate<LoanApplication> IS_SELF_EMPLOYED = LoanApplication::selfEmployed;
  static final Predicate<LoanApplication> IS_EXISTING_CUSTOMER = LoanApplication::existingCustomer;
  static final Validator<Integer> SELF_EMPLOYED_INCOME =
      min(40_000).withCode("income.min").withMessage("must be at least 40,000");

  static final Validator<LoanApplication> LOAN_APPLICATION =
      Vluent.validator(LoanApplication.class)
          .field("name", LoanApplication::name, notBlank())
          .field("email", LoanApplication::email, notBlank().andThen(email()))
          .field("birthDate", LoanApplication::birthDate, LEGAL_AGE)
          .field("address", LoanApplication::address, ADDRESS)
          .when(
              IS_SELF_EMPLOYED.and(IS_EXISTING_CUSTOMER.negate()),
              rules -> rules.field("income", LoanApplication::income, SELF_EMPLOYED_INCOME))
          .build();

  @Test
  public void introExampleShouldProduceDocumentedErrors() {
    LoanApplication application =
        new LoanApplication(
            "Ada",
            "ada@example.com",
            LocalDate.now().minusYears(17),
            new Address("Main 1", "123", "DE"),
            false,
            false,
            null);

    ValidationResult result = LOAN_APPLICATION.validate(application);

    // README: "birthDate age.min must be at least 18 years old [18]" and
    // "address.zipCode zip.de German zip code must have 5 digits [5]"
    assertThat(result.getErrors())
        .containsExactly(
            new ValidationError(
                "birthDate", "age.min", "must be at least 18 years old", List.of(18)),
            new ValidationError(
                "address.zipCode", "zip.de", "German zip code must have 5 digits", List.of(5)));
  }

  @Test
  public void introConditionShouldApplyToNewSelfEmployedCustomers() {
    LoanApplication application =
        new LoanApplication(
            "Ada",
            "ada@example.com",
            LocalDate.of(1980, 1, 1),
            new Address("Main 1", "12345", "DE"),
            true,
            false,
            10_000);

    assertThat(LOAN_APPLICATION.validate(application).getErrors())
        .extracting(ValidationError::path, ValidationError::code)
        .containsExactly(tuple("income", "income.min"));
  }

  // --- Quick start, step 3 ---

  @Test
  public void quickStartShouldValidateAddress() {
    Address address = new Address(" ", "1234", "DE");

    ValidationResult result = ADDRESS.validate(address);

    if (!result.isValid()) {
      for (ValidationError error : result.getErrors()) {
        assertThat(error.path()).isNotNull();
        assertThat(error.code()).isNotNull();
        assertThat(error.message()).isNotNull();
        assertThat(error.args()).isNotNull();
      }
    }
    assertThat(result.getErrors())
        .extracting(ValidationError::path, ValidationError::code)
        .containsExactly(tuple("street", "NotBlank"), tuple("zipCode", "zip.de"));
  }

  // --- Guide ---

  static final Validator<String> NO_SPACES =
      check(s -> !s.contains(" "), "no.spaces", "must not contain spaces");

  static final Validator<Integer> MIN_INCOME = min(40_000);

  @Test
  public void builtInRulesSectionCustomRule() {
    assertThat(NO_SPACES.validate("a b").getErrors())
        .extracting(ValidationError::code)
        .containsExactly("no.spaces");
  }

  @Test
  public void fieldsNestedObjectsAndCollections() {
    Validator<User> validator =
        Vluent.validator(User.class)
            // a property: errors appear under "birthDate"
            .field("birthDate", User::birthDate, LEGAL_AGE)
            // a nested object: errors of ADDRESS appear as "address.zipCode"
            .field("address", User::address, ADDRESS)
            // list elements: errors appear as "emails[1]" (for a Set, under "roles")
            .each("emails", User::emails, email())
            .build();

    User user =
        new User(
            LocalDate.of(1980, 1, 1),
            new Address("Main 1", "1", "DE"),
            List.of("a@example.com", "b"),
            false,
            false,
            null,
            null);

    assertThat(validator.validate(user).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("address.zipCode", "emails[1]");
  }

  @Test
  public void conditions() {
    Predicate<User> isSelfEmployed = User::selfEmployed;

    Validator<User> validator =
        Vluent.validator(User.class)
            .when(
                isSelfEmployed.and(User::isNewCustomer),
                rules ->
                    rules
                        .field("income", User::income, MIN_INCOME)
                        .field("taxId", User::taxId, notBlank()))
            .build();

    User user = new User(null, null, null, true, true, 100, " ");

    assertThat(validator.validate(user).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("income", "taxId");
  }

  @Test
  public void crossFieldRules() {
    Validator<Booking> validator =
        Vluent.validator(Booking.class)
            .rule(
                booking ->
                    booking.end().isAfter(booking.start())
                        ? valid()
                        : invalid("date.order", "must be after the start date").at("end"))
            .build();

    assertThat(
            validator
                .validate(new Booking(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 1)))
                .getErrors())
        .extracting(ValidationError::path)
        .containsExactly("end");
  }

  static final Validator<String> IS_ADMIN =
      role -> "admin".equals(role) ? valid() : invalid("not admin");

  @Test
  public void combiningAndCustomisingRules() {
    Validator<String> a = notBlank().and(maxLength(100));
    Validator<String> b = notBlank().andThen(email());
    Validator<LocalDate> c = notNull().andThen(past());
    Validator<Integer> d = min(18).withCode("age.min");
    Validator<String> e = notBlank().withMessage("Please enter your name");
    Validator<String> f =
        IS_ADMIN.invert().withCode("role.admin").withMessage("must not be an admin");

    assertThat(a.validate("x").isValid()).isTrue();
    assertThat(b.validate(" ").getErrors())
        .extracting(ValidationError::code)
        .containsExactly("NotBlank");
    assertThat(c.validate(null).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("NotNull");
    assertThat(d.validate(17).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("age.min");
    assertThat(e.validate(" ").getMessages()).containsExactly("Please enter your name");
    assertThat(f.validate("admin").getErrors())
        .containsExactly(new ValidationError("", "role.admin", "must not be an admin", null));
  }

  // --- Spring Boot section: @ValidateBeanWith ---

  public static class AddressValidator extends DelegatingValidator<Address> {
    public AddressValidator() {
      super(ADDRESS);
    }
  }

  @Test
  public void validateBeanWithKeepsPathAndMessage() {
    try (ValidatorFactory factory =
        Validation.byDefaultProvider()
            .configure()
            .messageInterpolator(new ParameterMessageInterpolator())
            .buildValidatorFactory()) {
      Set<ConstraintViolation<Address>> violations =
          factory.getValidator().validate(new Address("Main 1", "123", "DE"));

      assertThat(violations)
          .extracting(v -> v.getPropertyPath().toString(), ConstraintViolation::getMessage)
          .containsExactly(tuple("zipCode", "German zip code must have 5 digits"));
    }
  }
}
