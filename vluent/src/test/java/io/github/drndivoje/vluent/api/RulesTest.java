package io.github.drndivoje.vluent.api;

import static io.github.drndivoje.vluent.api.Rules.between;
import static io.github.drndivoje.vluent.api.Rules.check;
import static io.github.drndivoje.vluent.api.Rules.email;
import static io.github.drndivoje.vluent.api.Rules.future;
import static io.github.drndivoje.vluent.api.Rules.futureOrPresent;
import static io.github.drndivoje.vluent.api.Rules.length;
import static io.github.drndivoje.vluent.api.Rules.matches;
import static io.github.drndivoje.vluent.api.Rules.max;
import static io.github.drndivoje.vluent.api.Rules.maxLength;
import static io.github.drndivoje.vluent.api.Rules.min;
import static io.github.drndivoje.vluent.api.Rules.minLength;
import static io.github.drndivoje.vluent.api.Rules.negative;
import static io.github.drndivoje.vluent.api.Rules.negativeOrZero;
import static io.github.drndivoje.vluent.api.Rules.notBlank;
import static io.github.drndivoje.vluent.api.Rules.notEmpty;
import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.Rules.oneOf;
import static io.github.drndivoje.vluent.api.Rules.past;
import static io.github.drndivoje.vluent.api.Rules.pastOrPresent;
import static io.github.drndivoje.vluent.api.Rules.positive;
import static io.github.drndivoje.vluent.api.Rules.positiveOrZero;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

public class RulesTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);

  @SuppressWarnings("unchecked")
  private static <T> ValidationResult validate(Validator<? super T> rule, T value) {
    return rule.validate(value);
  }

  private static void assertValid(Validator<?> rule, Object value) {
    assertThat(validate((Validator<Object>) rule, value).isValid())
        .as("%s should be valid", value)
        .isTrue();
  }

  private static ValidationError assertInvalid(Validator<?> rule, Object value) {
    ValidationResult result = validate((Validator<Object>) rule, value);
    assertThat(result.getErrors()).as("%s should be invalid", value).hasSize(1);
    return result.getErrors().get(0);
  }

  // --- null policy and codes ---

  @DataProvider
  public Object[][] rulesThatAcceptNull() {
    return new Object[][] {
      {check(v -> false, "c", "m")},
      {oneOf("a")},
      {length(1, 2)},
      {minLength(1)},
      {maxLength(1)},
      {matches("x")},
      {email()},
      {min(1)},
      {max(1)},
      {between(1, 2)},
      {positive()},
      {positiveOrZero()},
      {negative()},
      {negativeOrZero()},
      {past()},
      {pastOrPresent()},
      {future()},
      {futureOrPresent()},
    };
  }

  @Test(dataProvider = "rulesThatAcceptNull")
  public void shouldTreatNullAsValid(Validator<?> rule) {
    assertValid(rule, null);
  }

  @Test
  public void notNullShouldRejectNull() {
    assertThat(assertInvalid(notNull(), null))
        .isEqualTo(new ValidationError("", "NotNull", "must not be null", null));
    assertValid(notNull(), "x");
  }

  @Test
  public void notBlankAndNotEmptyShouldRejectNull() {
    assertThat(assertInvalid(notBlank(), null).code()).isEqualTo("NotBlank");
    assertThat(assertInvalid(notEmpty(), null).code()).isEqualTo("NotEmpty");
  }

  @Test
  public void shouldUseBeanValidationConstraintNamesAsCodes() {
    assertThat(
            List.of(
                assertInvalid(notNull(), null).code(),
                assertInvalid(notBlank(), " ").code(),
                assertInvalid(notEmpty(), "").code(),
                assertInvalid(length(2, 3), "a").code(),
                assertInvalid(matches("x"), "y").code(),
                assertInvalid(email(), "x").code(),
                assertInvalid(min(2), 1).code(),
                assertInvalid(max(2), 3).code(),
                assertInvalid(positive(), 0).code(),
                assertInvalid(positiveOrZero(), -1).code(),
                assertInvalid(negative(), 0).code(),
                assertInvalid(negativeOrZero(), 1).code(),
                assertInvalid(past(CLOCK), LocalDate.of(2027, 1, 1)).code(),
                assertInvalid(pastOrPresent(CLOCK), LocalDate.of(2027, 1, 1)).code(),
                assertInvalid(future(CLOCK), LocalDate.of(2025, 1, 1)).code(),
                assertInvalid(futureOrPresent(CLOCK), LocalDate.of(2025, 1, 1)).code()))
        .containsExactly(
            "NotNull",
            "NotBlank",
            "NotEmpty",
            "Size",
            "Pattern",
            "Email",
            "Min",
            "Max",
            "Positive",
            "PositiveOrZero",
            "Negative",
            "NegativeOrZero",
            "Past",
            "PastOrPresent",
            "Future",
            "FutureOrPresent");
  }

  // --- general ---

  @Test
  public void checkShouldUsePredicateCodeMessageAndArgs() {
    Validator<String> noSpaces =
        check(s -> !s.contains(" "), "no.spaces", "must not contain spaces", 1, "x");

    assertValid(noSpaces, "abc");
    assertThat(assertInvalid(noSpaces, "a b"))
        .isEqualTo(
            new ValidationError("", "no.spaces", "must not contain spaces", List.of(1, "x")));
  }

  @Test
  public void checkShouldCopyArgs() {
    Object[] args = {1};
    Validator<String> rule = check(s -> false, "c", "m", args);
    args[0] = 2;

    assertThat(assertInvalid(rule, "x").args()).containsExactly(1);
  }

  @Test
  public void checkShouldRejectNullArguments() {
    assertThatThrownBy(() -> check(null, "c", "m")).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> check(v -> true, null, "m")).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> check(v -> true, "c", null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  public void oneOfShouldAcceptAllowedValuesOnly() {
    Validator<String> rule = oneOf("DE", "AT");

    assertValid(rule, "DE");
    assertValid(rule, "AT");
    assertThat(assertInvalid(rule, "CH"))
        .isEqualTo(
            new ValidationError(
                "", "OneOf", "must be one of [DE, AT]", List.of(List.of("DE", "AT"))));
    assertValid(oneOf(Set.of(1, 2)), 2);
  }

  @Test
  public void oneOfShouldRejectInvalidParameters() {
    assertThatThrownBy(() -> oneOf(List.of())).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> oneOf("a", null)).isInstanceOf(NullPointerException.class);
  }

  // --- strings ---

  @Test
  public void notBlankShouldRequireNonWhitespaceCharacter() {
    assertValid(notBlank(), "a");
    assertValid(notBlank(), " a ");
    assertValid(notBlank(), new StringBuilder("a"));
    assertThat(assertInvalid(notBlank(), "").message()).isEqualTo("must not be blank");
    assertInvalid(notBlank(), " \t\n");
  }

  @Test
  public void notEmptyShouldSupportStringsCollectionsMapsAndArrays() {
    assertValid(notEmpty(), " ");
    assertValid(notEmpty(), List.of(1));
    assertValid(notEmpty(), Map.of(1, 1));
    assertValid(notEmpty(), new int[] {1});
    assertInvalid(notEmpty(), "");
    assertInvalid(notEmpty(), List.of());
    assertInvalid(notEmpty(), Map.of());
    assertInvalid(notEmpty(), new String[0]);
  }

  @Test
  public void notEmptyShouldFailForUnsupportedType() {
    assertThatThrownBy(() -> validate(notEmpty(), 1))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("java.lang.Integer");
  }

  @Test
  public void lengthShouldCheckInclusiveBounds() {
    Validator<String> rule = length(2, 3);

    assertValid(rule, "ab");
    assertValid(rule, "abc");
    assertThat(assertInvalid(rule, "a"))
        .isEqualTo(
            new ValidationError("", "Size", "length must be between 2 and 3", List.of(2, 3)));
    assertInvalid(rule, "abcd");
  }

  @Test
  public void minAndMaxLengthShouldCheckOneBound() {
    assertValid(minLength(2), "ab");
    assertThat(assertInvalid(minLength(2), "a"))
        .isEqualTo(
            new ValidationError(
                "", "Size", "length must be at least 2", List.of(2, Integer.MAX_VALUE)));
    assertValid(maxLength(2), "ab");
    assertThat(assertInvalid(maxLength(2), "abc"))
        .isEqualTo(new ValidationError("", "Size", "length must be at most 2", List.of(0, 2)));
  }

  @Test
  public void lengthShouldRejectInvalidBounds() {
    assertThatThrownBy(() -> length(3, 2)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> length(-1, 2)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> minLength(-1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> maxLength(-1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void matchesShouldMatchWholeValue() {
    Validator<String> rule = matches("\\d{5}");

    assertValid(rule, "12345");
    assertInvalid(rule, "123456");
    assertThat(assertInvalid(rule, "a12345"))
        .isEqualTo(new ValidationError("", "Pattern", "must match \"\\d{5}\"", List.of("\\d{5}")));
    assertValid(matches(Pattern.compile("[a-z]+", Pattern.CASE_INSENSITIVE)), "AbC");
  }

  @Test
  public void emailShouldAcceptWellFormedAddresses() {
    for (String address :
        List.of(
            "a@b.co",
            "john.doe@example.com",
            "john+tag@mail.example.com",
            "o'brien@example.ie",
            "user@xn--bcher-kva.de",
            "jürgen@bücher.de")) {
      assertValid(email(), address);
    }
  }

  @Test
  public void emailShouldRejectMalformedAddresses() {
    for (String address :
        List.of(
            "",
            "plain",
            "@example.com",
            "john@",
            "john@localhost",
            "john@@example.com",
            "john doe@example.com",
            ".john@example.com",
            "john.@example.com",
            "jo..hn@example.com",
            "john@example..com",
            "john@-example.com",
            "john@example-.com",
            "john@exa_mple.com",
            "a".repeat(65) + "@example.com")) {
      assertThat(assertInvalid(email(), address).message())
          .isEqualTo("must be a well-formed email address");
    }
  }

  @Test
  public void emailShouldBeFastForPathologicalInput() {
    String input = "a".repeat(50_000) + "@" + "a.".repeat(50_000);
    long start = System.nanoTime();

    assertInvalid(email(), input);

    assertThat(System.nanoTime() - start).isLessThan(1_000_000_000L);
  }

  // --- comparables ---

  @Test
  public void minMaxAndBetweenShouldBeInclusive() {
    assertValid(min(18), 18);
    assertThat(assertInvalid(min(18), 17))
        .isEqualTo(
            new ValidationError("", "Min", "must be greater than or equal to 18", List.of(18)));
    assertValid(max(10L), 10L);
    assertThat(assertInvalid(max(10L), 11L))
        .isEqualTo(
            new ValidationError("", "Max", "must be less than or equal to 10", List.of(10L)));
    assertValid(between(1, 3), 1);
    assertValid(between(1, 3), 3);
    assertThat(assertInvalid(between(1, 3), 4))
        .isEqualTo(new ValidationError("", "Range", "must be between 1 and 3", List.of(1, 3)));
  }

  @Test
  public void comparableRulesShouldWorkWithDatesAndBigDecimals() {
    assertValid(min(LocalDate.of(2026, 1, 1)), LocalDate.of(2026, 1, 1));
    assertInvalid(min(LocalDate.of(2026, 1, 1)), LocalDate.of(2025, 12, 31));
    assertValid(between(new BigDecimal("0.5"), new BigDecimal("1.0")), new BigDecimal("1.00"));
  }

  @Test
  public void betweenShouldRejectInvalidBounds() {
    assertThatThrownBy(() -> between(3, 1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> min(null)).isInstanceOf(NullPointerException.class);
  }

  // --- numbers ---

  @Test
  public void signRulesShouldSupportAllNumberTypes() {
    for (Number positive :
        List.<Number>of(1, 1L, 0.1, 0.1f, (short) 1, new BigDecimal("0.01"), BigInteger.ONE)) {
      assertValid(positive(), positive);
      assertValid(positiveOrZero(), positive);
      assertInvalid(negative(), positive);
      assertInvalid(negativeOrZero(), positive);
    }
    for (Number zero : List.<Number>of(0, 0L, 0.0, -0.0, BigDecimal.ZERO, BigInteger.ZERO)) {
      assertInvalid(positive(), zero);
      assertValid(positiveOrZero(), zero);
      assertInvalid(negative(), zero);
      assertValid(negativeOrZero(), zero);
    }
    assertValid(negative(), new BigDecimal("-0.01"));
    assertValid(negative(), -0.5);
  }

  @Test
  public void signRulesShouldRejectNaN() {
    assertInvalid(positive(), Double.NaN);
    assertInvalid(positiveOrZero(), Double.NaN);
    assertInvalid(negative(), Float.NaN);
    assertInvalid(negativeOrZero(), Float.NaN);
  }

  // --- dates ---

  @Test
  public void pastAndFutureShouldCompareWithClock() {
    LocalDate today = LocalDate.of(2026, 6, 15);

    assertValid(past(CLOCK), today.minusDays(1));
    assertInvalid(past(CLOCK), today);
    assertValid(pastOrPresent(CLOCK), today);
    assertInvalid(pastOrPresent(CLOCK), today.plusDays(1));
    assertValid(future(CLOCK), today.plusDays(1));
    assertInvalid(future(CLOCK), today);
    assertValid(futureOrPresent(CLOCK), today);
    assertInvalid(futureOrPresent(CLOCK), today.minusDays(1));
  }

  @Test
  public void pastShouldSupportTemporalTypes() {
    Instant now = CLOCK.instant();

    assertValid(past(CLOCK), now.minusSeconds(1));
    assertInvalid(past(CLOCK), now.plusSeconds(1));
    assertValid(past(CLOCK), LocalDateTime.of(2026, 6, 15, 11, 59));
    assertValid(past(CLOCK), ZonedDateTime.of(2026, 6, 15, 13, 0, 0, 0, ZoneOffset.ofHours(2)));
    assertInvalid(past(CLOCK), OffsetDateTime.of(2026, 6, 15, 13, 0, 0, 0, ZoneOffset.UTC));
    assertValid(past(CLOCK), YearMonth.of(2026, 5));
    assertInvalid(past(CLOCK), YearMonth.of(2026, 6));
    assertValid(past(CLOCK), Year.of(2025));
  }

  @Test
  public void pastShouldFailForUnsupportedType() {
    assertThatThrownBy(() -> validate(past(CLOCK), LocalTime.NOON))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("java.time.LocalTime");
  }

  @Test
  public void defaultClockShouldBeReadAtValidationTime() {
    assertValid(past(), LocalDate.now().minusDays(1));
    assertValid(future(), LocalDate.now().plusDays(1));
  }

  // --- usage and type inference ---

  record User(String name, String email, Integer age, String country, LocalDate birthDate) {}

  @Test
  public void shouldComposeInValidatorBuilder() {
    Validator<String> name = notBlank();
    Validator<String> shortName = notBlank().and(maxLength(5));
    Validator<LocalDate> birthDate = notNull().andThen(past(CLOCK));

    Validator<User> validator =
        Vluent.validator(User.class)
            .field("name", User::name, name.and(shortName))
            .field("email", User::email, notBlank().andThen(email()))
            .field("age", User::age, between(18, 130))
            .field("country", User::country, oneOf("DE", "AT", "CH"))
            .field("birthDate", User::birthDate, birthDate)
            .build();

    assertThat(
            validator
                .validate(new User("Bob", "bob@example.com", 30, "DE", LocalDate.of(1990, 1, 1)))
                .isValid())
        .isTrue();
    assertThat(validator.validate(new User("Robert", "bob", 12, "FR", null)).getErrors())
        .extracting(ValidationError::path, ValidationError::code)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("name", "Size"),
            org.assertj.core.groups.Tuple.tuple("email", "Email"),
            org.assertj.core.groups.Tuple.tuple("age", "Range"),
            org.assertj.core.groups.Tuple.tuple("country", "OneOf"),
            org.assertj.core.groups.Tuple.tuple("birthDate", "NotNull"));
  }

  @Test
  public void shouldInferTypeFromAssignmentTarget() {
    // these must compile: the receiver is a Validator<CharSequence> / Validator<Object>
    Validator<String> name = notBlank().withMessage("Please enter your name");
    Validator<String> zip = matches("\\d{5}").withCode("zip.de");
    Validator<String> notAdmin = oneOf("admin").invert();
    Validator<LocalDate> required = notNull().withCode("required");
    Validator<String> email = notBlank().andThen(email()).withCode("email");

    assertThat(assertInvalid(name, " ").message()).isEqualTo("Please enter your name");
    assertThat(assertInvalid(zip, "1").code()).isEqualTo("zip.de");
    assertInvalid(notAdmin, "admin");
    assertThat(assertInvalid(required, null).code()).isEqualTo("required");
    assertThat(assertInvalid(email, "x").code()).isEqualTo("email");
  }

  @Test
  public void shouldBeCustomizable() {
    Validator<Integer> adult = min(18).withCode("age.min").withMessage("must be an adult");

    assertThat(assertInvalid(adult, 17))
        .isEqualTo(new ValidationError("", "age.min", "must be an adult", List.of(18)));
  }
}
