package io.github.drndivoje.vluent.api;

import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Predicate;
import org.testng.annotations.Test;

public class ValidatorBuilderTest {

  record Address(String zipCode, String country) {}

  record User(
      String name,
      LocalDate birthDate,
      List<String> emails,
      Set<String> roles,
      Address address,
      boolean selfEmployed,
      Integer income) {}

  record Booking(LocalDate start, LocalDate end) {}

  static final Validator<String> NOT_BLANK =
      s -> s != null && !s.isBlank() ? valid() : invalid("required", "must not be blank");

  static final Validator<String> GERMAN_ZIP =
      zip ->
          zip == null || zip.matches("\\d{5}")
              ? valid()
              : invalid("zip.de", "must have 5 digits", 5);

  static final Validator<Address> ADDRESS =
      Vluent.validator(Address.class)
          .field("zipCode", Address::zipCode, NOT_BLANK)
          .when(
              a -> "DE".equals(a.country()),
              rules -> rules.field("zipCode", Address::zipCode, GERMAN_ZIP))
          .build();

  static final Validator<Integer> MIN_INCOME =
      income ->
          income != null && income >= 40_000 ? valid() : invalid("income.min", "too low", 40_000);

  static User user(String name, List<String> emails, Address address) {
    return new User(name, LocalDate.of(1980, 1, 1), emails, Set.of(), address, false, null);
  }

  static User validUser() {
    return user("Bob", List.of("bob@example.com"), new Address("12345", "DE"));
  }

  @Test
  public void shouldPassValidObject() {
    Validator<User> validator =
        Vluent.validator(User.class)
            .field("name", User::name, NOT_BLANK)
            .each("emails", User::emails, NOT_BLANK)
            .field("address", User::address, ADDRESS)
            .build();

    assertThat(validator.validate(validUser()).isValid()).isTrue();
  }

  @Test
  public void shouldPassWithoutRules() {
    assertThat(Vluent.validator(User.class).build().validate(validUser()).isValid()).isTrue();
  }

  @Test
  public void shouldReportFieldErrorUnderPath() {
    Validator<User> validator =
        Vluent.validator(User.class).field("name", User::name, NOT_BLANK).build();

    assertThat(validator.validate(user(" ", List.of(), null)).getErrors())
        .containsExactly(new ValidationError("name", "required", "must not be blank", null));
  }

  @Test
  public void shouldReportEmptyPathOnObjectItself() {
    Validator<User> validator =
        Vluent.validator(User.class).field("", User::name, NOT_BLANK).build();

    assertThat(validator.validate(user(" ", List.of(), null)).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("");
  }

  @Test
  public void shouldCombineNestedPathsAndKeepArguments() {
    Validator<User> validator =
        Vluent.validator(User.class).field("address", User::address, ADDRESS).build();

    assertThat(validator.validate(user("Bob", List.of(), new Address("123", "DE"))).getErrors())
        .containsExactly(
            new ValidationError("address.zipCode", "zip.de", "must have 5 digits", List.of(5)));
  }

  @Test
  public void shouldTreatNullNestedObjectAsValid() {
    Validator<User> validator =
        Vluent.validator(User.class).field("address", User::address, ADDRESS).build();

    assertThat(validator.validate(user("Bob", List.of(), null)).isValid()).isTrue();
  }

  @Test
  public void shouldTreatNullRootObjectAsValid() {
    Validator<User> validator =
        Vluent.validator(User.class).field("name", User::name, NOT_BLANK).build();

    assertThat(validator.validate(null).isValid()).isTrue();
  }

  @Test
  public void shouldPassNullPropertyToValidator() {
    Validator<User> validator =
        Vluent.validator(User.class).field("name", User::name, NOT_BLANK).build();

    assertThat(validator.validate(user(null, List.of(), null)).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("name");
  }

  @Test
  public void shouldIndexListElementsOnly() {
    Validator<User> validator =
        Vluent.validator(User.class)
            .each("emails", User::emails, NOT_BLANK)
            .each("roles", User::roles, NOT_BLANK)
            .build();
    User user =
        new User(
            "Bob",
            null,
            List.of("a@b.c", " ", "d@e.f"),
            new LinkedHashSet<>(List.of(" ")),
            null,
            false,
            null);

    assertThat(validator.validate(user).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("emails[1]", "roles");
  }

  @Test
  public void shouldIndexNestedListElements() {
    record Customer(List<Address> addresses) {}
    Validator<Customer> validator =
        Vluent.validator(Customer.class).each("addresses", Customer::addresses, ADDRESS).build();

    Customer customer = new Customer(List.of(new Address("12345", "DE"), new Address("", "AT")));

    assertThat(validator.validate(customer).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("addresses[1].zipCode");
  }

  @Test
  public void shouldTreatNullCollectionAsEmpty() {
    Validator<User> validator =
        Vluent.validator(User.class).each("emails", User::emails, NOT_BLANK).build();

    assertThat(validator.validate(user("Bob", null, null)).isValid()).isTrue();
  }

  @Test
  public void shouldRunConditionalRulesOnlyIfConditionIsTrue() {
    Validator<User> validator =
        Vluent.validator(User.class)
            .when(
                User::selfEmployed,
                rules ->
                    rules
                        .field("income", User::income, MIN_INCOME)
                        .field("name", User::name, NOT_BLANK))
            .build();
    User employed = new User(" ", null, List.of(), Set.of(), null, false, 10);
    User selfEmployed = new User(" ", null, List.of(), Set.of(), null, true, 10);

    assertThat(validator.validate(employed).isValid()).isTrue();
    assertThat(validator.validate(selfEmployed).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("income", "name");
  }

  @Test
  public void shouldSupportNestedAndCombinedConditions() {
    Predicate<User> selfEmployed = User::selfEmployed;
    Predicate<User> hasIncome = u -> u.income() != null;
    Validator<User> validator =
        Vluent.validator(User.class)
            .when(
                selfEmployed,
                outer ->
                    outer.when(
                        hasIncome.negate(),
                        inner -> inner.field("income", User::income, MIN_INCOME)))
            .when(
                selfEmployed.and(hasIncome),
                rules -> rules.field("income", User::income, MIN_INCOME))
            .build();

    assertThat(validator.validate(new User("Bob", null, null, null, null, true, null)).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("income.min");
    assertThat(validator.validate(new User("Bob", null, null, null, null, true, 10)).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("income.min");
    assertThat(validator.validate(new User("Bob", null, null, null, null, false, null)).isValid())
        .isTrue();
  }

  @Test
  public void shouldPlaceCrossFieldErrorWithAt() {
    Validator<Booking> validator =
        Vluent.validator(Booking.class)
            .rule(
                b ->
                    b.end().isAfter(b.start())
                        ? valid()
                        : invalid("date.order", "must be after the start date").at("end"))
            .build();
    record Trip(Booking booking) {}
    Validator<Trip> trip =
        Vluent.validator(Trip.class).field("booking", Trip::booking, validator).build();

    Booking booking = new Booking(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 1));

    assertThat(trip.validate(new Trip(booking)).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("booking.end");
  }

  @Test
  public void shouldReportErrorsOfAllRulesInOrder() {
    Validator<User> validator =
        Vluent.validator(User.class)
            .rule(u -> invalid("first", "first"))
            .field("name", User::name, NOT_BLANK)
            .rule(u -> invalid("last", "last"))
            .build();

    assertThat(validator.validate(user(" ", List.of(), null)).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("first", "required", "last");
  }

  @Test
  public void shouldNotBeAffectedByRulesAddedAfterBuild() {
    ValidatorBuilder<User> builder =
        Vluent.validator(User.class).field("name", User::name, NOT_BLANK);
    Validator<User> validator = builder.build();

    builder.rule(u -> invalid("late", "added after build"));

    assertThat(validator.validate(validUser()).isValid()).isTrue();
    assertThat(builder.build().validate(validUser()).isValid()).isFalse();
  }

  @Test
  public void shouldAcceptValidatorsOfSuperTypes() {
    Validator<CharSequence> notEmpty = s -> s.length() > 0 ? valid() : invalid("empty", "empty");
    Validator<Object> notNull = o -> o != null ? valid() : invalid("null", "null");
    Validator<Object> userRule = o -> valid();

    Validator<User> validator =
        Vluent.validator(User.class)
            .field("name", User::name, notEmpty)
            .field("birthDate", User::birthDate, notNull)
            .each("emails", User::emails, notEmpty)
            .rule(userRule)
            .build();

    assertThat(validator.validate(user("", List.of(""), null)).getErrors())
        .extracting(ValidationError::path)
        .containsExactly("name", "emails[0]");
  }

  @Test
  public void shouldPropagateExceptions() {
    Validator<User> validator =
        Vluent.validator(User.class)
            .field(
                "name",
                User::name,
                name -> {
                  throw new IllegalStateException("bug");
                })
            .build();

    assertThatThrownBy(() -> validator.validate(validUser()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("bug");
  }

  @Test
  public void shouldFailIfValidatorReturnsNull() {
    Validator<String> broken = name -> null;
    Validator<User> validator =
        Vluent.validator(User.class).field("name", User::name, broken).build();

    assertThatThrownBy(() -> validator.validate(validUser()))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("returned null");
  }

  @Test
  public void shouldRejectNullArguments() {
    ValidatorBuilder<User> builder = Vluent.validator(User.class);

    assertThatThrownBy(() -> Vluent.validator(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> builder.field(null, User::name, NOT_BLANK))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("path must not be null");
    assertThatThrownBy(() -> builder.field("name", null, NOT_BLANK))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> builder.each("emails", User::emails, null))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> builder.rule(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> builder.when(null, rules -> {}))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  public void shouldBeUsableFromManyThreads() throws Exception {
    Validator<User> validator =
        Vluent.validator(User.class)
            .field("name", User::name, NOT_BLANK)
            .each("emails", User::emails, NOT_BLANK)
            .field("address", User::address, ADDRESS)
            .build();
    User invalid = user(" ", List.of("a", " "), new Address("1", "DE"));

    ExecutorService executor = Executors.newFixedThreadPool(8);
    try {
      List<Future<ValidationResult>> futures = new ArrayList<>();
      for (int i = 0; i < 1_000; i++) {
        futures.add(executor.submit(() -> validator.validate(invalid)));
      }
      for (Future<ValidationResult> future : futures) {
        assertThat(future.get().getErrors())
            .extracting(ValidationError::path)
            .containsExactly("name", "emails[1]", "address.zipCode");
      }
    } finally {
      executor.shutdownNow();
    }
  }
}
