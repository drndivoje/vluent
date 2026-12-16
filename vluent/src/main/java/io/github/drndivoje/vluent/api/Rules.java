package io.github.drndivoje.vluent.api;

import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.temporal.Temporal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Built-in rules for common checks. Import them statically:
 *
 * <pre>{@code
 * import static io.github.drndivoje.vluent.api.Rules.*;
 *
 * Vluent.validator(User.class)
 *     .field("name", User::name, notBlank().and(maxLength(100)))
 *     .field("age", User::age, between(18, 130))
 *     .field("email", User::email, notBlank().andThen(email()))
 *     .field("country", User::country, oneOf("DE", "AT", "CH"))
 *     .build();
 * }</pre>
 *
 * <p><b>{@code null} values:</b> {@link #notNull()}, {@link #notBlank()} and {@link #notEmpty()}
 * reject {@code null}; every other rule treats it as valid, like Bean Validation. Combine a rule
 * with one of the three to make a value required: {@code notNull().andThen(past())}.
 *
 * <p><b>Error codes:</b> the codes are the names of the matching Bean Validation constraints, e.g.
 * {@code NotBlank}, {@code Size} or {@code Min}. The errors of a Vluent rule and of the matching
 * annotation therefore resolve the same {@code messages.properties} key. The error arguments are
 * the rule parameters in the order documented on each method. Note that they are not indexed like
 * the arguments Spring adds to Bean Validation errors, which start with the field name.
 *
 * <p><b>Customisation:</b> change the code or message of any rule with {@link
 * Validator#withCode(String)} and {@link Validator#withMessage(String)}. Write a one-line custom
 * rule with {@link #check(Predicate, String, String, Object...)}.
 *
 * <p>All rules are immutable and thread-safe. Rules that take parameters check them when the rule
 * is created and throw {@link IllegalArgumentException} or {@link NullPointerException} for invalid
 * ones.
 */
public final class Rules {

  private Rules() {}

  // --- general ---

  /**
   * A custom rule: the value is valid if the predicate is true. {@code null} is valid and is not
   * passed to the predicate.
   *
   * <pre>{@code
   * Validator<String> NO_SPACES = check(s -> !s.contains(" "), "no.spaces", "must not contain spaces");
   * }</pre>
   *
   * @param test the predicate that a valid value satisfies
   * @param code the error code
   * @param message the default error message
   * @param args the error arguments
   * @param <T> the type of the value
   * @return the rule
   * @throws NullPointerException if {@code test}, {@code code} or {@code message} is {@code null}
   */
  public static <T> Validator<T> check(
      Predicate<? super T> test, String code, String message, Object... args) {
    Objects.requireNonNull(test, "test must not be null");
    Objects.requireNonNull(code, "code must not be null");
    Objects.requireNonNull(message, "message must not be null");
    Object[] copy = args == null ? new Object[0] : args.clone();
    return value -> value == null || test.test(value) ? valid() : invalid(code, message, copy);
  }

  /**
   * The value must not be {@code null}. Code {@code NotNull}, no arguments.
   *
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T> Validator<T> notNull() {
    return value -> value != null ? valid() : invalid("NotNull", "must not be null");
  }

  /**
   * The value must be one of the allowed values, compared with {@code equals}. Code {@code OneOf},
   * arguments {@code [allowed]} (a list).
   *
   * @param allowed the allowed values
   * @param <T> the type of the value
   * @return the rule
   * @throws NullPointerException if an allowed value is {@code null}
   * @throws IllegalArgumentException if no value is given
   */
  @SafeVarargs
  public static <T> Validator<T> oneOf(T... allowed) {
    return oneOf(List.of(allowed));
  }

  /**
   * The value must be one of the allowed values, compared with {@code equals}. Code {@code OneOf},
   * arguments {@code [allowed]} (a list).
   *
   * @param allowed the allowed values; the collection is copied
   * @param <T> the type of the value
   * @return the rule
   * @throws NullPointerException if {@code allowed} or one of its elements is {@code null}
   * @throws IllegalArgumentException if {@code allowed} is empty
   */
  public static <T> Validator<T> oneOf(Collection<? extends T> allowed) {
    List<T> values = List.copyOf(allowed);
    if (values.isEmpty()) {
      throw new IllegalArgumentException("allowed values must not be empty");
    }
    Set<T> lookup = Set.copyOf(values);
    return check(lookup::contains, "OneOf", "must be one of " + values, values);
  }

  // --- strings ---

  /**
   * The value must not be {@code null} and must contain at least one non-whitespace character. Code
   * {@code NotBlank}, no arguments.
   *
   * @param <S> the type of the value
   * @return the rule
   */
  public static <S extends CharSequence> Validator<S> notBlank() {
    return value ->
        value != null && hasText(value) ? valid() : invalid("NotBlank", "must not be blank");
  }

  /**
   * The value must not be {@code null} or empty. Supported types: {@link CharSequence}, {@link
   * Collection}, {@link Map} and arrays. Code {@code NotEmpty}, no arguments.
   *
   * @param <T> the type of the value
   * @return the rule
   * @throws IllegalArgumentException when validating a value of another type
   */
  public static <T> Validator<T> notEmpty() {
    return value ->
        value != null && !isEmpty(value) ? valid() : invalid("NotEmpty", "must not be empty");
  }

  /**
   * The length of the value must be between {@code min} and {@code max}, inclusive. Code {@code
   * Size}, arguments {@code [min, max]}.
   *
   * @param min the minimum length
   * @param max the maximum length
   * @param <S> the type of the value
   * @return the rule
   * @throws IllegalArgumentException if {@code min} is negative or greater than {@code max}
   */
  public static <S extends CharSequence> Validator<S> length(int min, int max) {
    checkBounds(min, max);
    return check(
        s -> s.length() >= min && s.length() <= max,
        "Size",
        "length must be between " + min + " and " + max,
        min,
        max);
  }

  /**
   * The length of the value must be at least {@code min}. Code {@code Size}, arguments {@code [min,
   * Integer.MAX_VALUE]}.
   *
   * @param min the minimum length
   * @param <S> the type of the value
   * @return the rule
   * @throws IllegalArgumentException if {@code min} is negative
   */
  public static <S extends CharSequence> Validator<S> minLength(int min) {
    checkBounds(min, Integer.MAX_VALUE);
    return check(
        s -> s.length() >= min, "Size", "length must be at least " + min, min, Integer.MAX_VALUE);
  }

  /**
   * The length of the value must be at most {@code max}. Code {@code Size}, arguments {@code [0,
   * max]}.
   *
   * @param max the maximum length
   * @param <S> the type of the value
   * @return the rule
   * @throws IllegalArgumentException if {@code max} is negative
   */
  public static <S extends CharSequence> Validator<S> maxLength(int max) {
    checkBounds(0, max);
    return check(s -> s.length() <= max, "Size", "length must be at most " + max, 0, max);
  }

  /**
   * The whole value must match the regular expression. Code {@code Pattern}, arguments {@code
   * [regex]}.
   *
   * @param regex the regular expression; it is compiled once, when the rule is created
   * @param <S> the type of the value
   * @return the rule
   * @throws java.util.regex.PatternSyntaxException if the expression is invalid
   */
  public static <S extends CharSequence> Validator<S> matches(String regex) {
    return matches(Pattern.compile(regex));
  }

  /**
   * The whole value must match the pattern. Code {@code Pattern}, arguments {@code [regex]}.
   *
   * @param pattern the pattern
   * @param <S> the type of the value
   * @return the rule
   */
  public static <S extends CharSequence> Validator<S> matches(Pattern pattern) {
    Objects.requireNonNull(pattern, "pattern must not be null");
    String regex = pattern.pattern();
    return check(
        s -> pattern.matcher(s).matches(), "Pattern", "must match \"" + regex + "\"", regex);
  }

  /**
   * The value must be a well-formed email address. Code {@code Email}, no arguments.
   *
   * <p>The check is deliberately simple and does not use a regular expression. It accepts {@code
   * local@domain}, where the local part has at most 64 characters, contains no whitespace and does
   * not start or end with a dot or contain two dots in a row, and the domain has at least two
   * labels of letters, digits and hyphens, e.g. {@code example.com}. Quoted local parts and IP
   * address domains are not accepted. The only way to know that an address exists is to send an
   * email to it.
   *
   * @param <S> the type of the value
   * @return the rule
   */
  public static <S extends CharSequence> Validator<S> email() {
    return check(s -> isEmail(s.toString()), "Email", "must be a well-formed email address");
  }

  // --- comparables (numbers, dates, ...) ---

  /**
   * The value must be greater than or equal to {@code min}. Code {@code Min}, arguments {@code
   * [min]}.
   *
   * <p>The rule has the type of its parameter: {@code min(18)} validates {@code Integer} values,
   * {@code min(18L)} validates {@code Long} values.
   *
   * @param min the minimum
   * @param <C> the type of the value
   * @return the rule
   */
  public static <C extends Comparable<? super C>> Validator<C> min(C min) {
    Objects.requireNonNull(min, "min must not be null");
    return check(
        value -> value.compareTo(min) >= 0, "Min", "must be greater than or equal to " + min, min);
  }

  /**
   * The value must be less than or equal to {@code max}. Code {@code Max}, arguments {@code [max]}.
   *
   * @param max the maximum
   * @param <C> the type of the value
   * @return the rule
   */
  public static <C extends Comparable<? super C>> Validator<C> max(C max) {
    Objects.requireNonNull(max, "max must not be null");
    return check(
        value -> value.compareTo(max) <= 0, "Max", "must be less than or equal to " + max, max);
  }

  /**
   * The value must be between {@code min} and {@code max}, inclusive. Code {@code Range}, arguments
   * {@code [min, max]}.
   *
   * @param min the minimum
   * @param max the maximum
   * @param <C> the type of the value
   * @return the rule
   * @throws IllegalArgumentException if {@code min} is greater than {@code max}
   */
  public static <C extends Comparable<? super C>> Validator<C> between(C min, C max) {
    Objects.requireNonNull(min, "min must not be null");
    Objects.requireNonNull(max, "max must not be null");
    if (min.compareTo(max) > 0) {
      throw new IllegalArgumentException("min " + min + " is greater than max " + max);
    }
    return check(
        value -> value.compareTo(min) >= 0 && value.compareTo(max) <= 0,
        "Range",
        "must be between " + min + " and " + max,
        min,
        max);
  }

  // --- numbers ---

  /**
   * The value must be greater than 0. Code {@code Positive}, no arguments.
   *
   * @param <N> the type of the value
   * @return the rule
   */
  public static <N extends Number> Validator<N> positive() {
    return sign(sign -> sign > 0, "Positive", "must be greater than 0");
  }

  /**
   * The value must be greater than or equal to 0. Code {@code PositiveOrZero}, no arguments.
   *
   * @param <N> the type of the value
   * @return the rule
   */
  public static <N extends Number> Validator<N> positiveOrZero() {
    return sign(sign -> sign >= 0, "PositiveOrZero", "must be greater than or equal to 0");
  }

  /**
   * The value must be less than 0. Code {@code Negative}, no arguments.
   *
   * @param <N> the type of the value
   * @return the rule
   */
  public static <N extends Number> Validator<N> negative() {
    return sign(sign -> sign < 0, "Negative", "must be less than 0");
  }

  /**
   * The value must be less than or equal to 0. Code {@code NegativeOrZero}, no arguments.
   *
   * @param <N> the type of the value
   * @return the rule
   */
  public static <N extends Number> Validator<N> negativeOrZero() {
    return sign(sign -> sign <= 0, "NegativeOrZero", "must be less than or equal to 0");
  }

  // --- dates and times ---

  /**
   * The value must be in the past. Supported types: {@link LocalDate}, {@link LocalDateTime},
   * {@link Instant}, {@link ZonedDateTime}, {@link OffsetDateTime}, {@link YearMonth} and {@link
   * Year}. The current time is read from the system clock each time the rule runs. Code {@code
   * Past}, no arguments.
   *
   * @param <T> the type of the value
   * @return the rule
   * @throws IllegalArgumentException when validating a value of another type
   */
  public static <T extends Temporal> Validator<T> past() {
    return temporal(Clock::systemDefaultZone, c -> c < 0, "Past", "must be a past date");
  }

  /**
   * Like {@link #past()}, with the current time read from the given clock.
   *
   * @param clock the clock that provides the current time
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T extends Temporal> Validator<T> past(Clock clock) {
    return temporal(fixed(clock), c -> c < 0, "Past", "must be a past date");
  }

  /**
   * The value must be in the past or the present. See {@link #past()} for the supported types. Code
   * {@code PastOrPresent}, no arguments.
   *
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T extends Temporal> Validator<T> pastOrPresent() {
    return temporal(Clock::systemDefaultZone, c -> c <= 0, "PastOrPresent", PAST_OR_PRESENT);
  }

  /**
   * Like {@link #pastOrPresent()}, with the current time read from the given clock.
   *
   * @param clock the clock that provides the current time
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T extends Temporal> Validator<T> pastOrPresent(Clock clock) {
    return temporal(fixed(clock), c -> c <= 0, "PastOrPresent", PAST_OR_PRESENT);
  }

  /**
   * The value must be in the future. See {@link #past()} for the supported types. Code {@code
   * Future}, no arguments.
   *
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T extends Temporal> Validator<T> future() {
    return temporal(Clock::systemDefaultZone, c -> c > 0, "Future", "must be a future date");
  }

  /**
   * Like {@link #future()}, with the current time read from the given clock.
   *
   * @param clock the clock that provides the current time
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T extends Temporal> Validator<T> future(Clock clock) {
    return temporal(fixed(clock), c -> c > 0, "Future", "must be a future date");
  }

  /**
   * The value must be in the present or the future. See {@link #past()} for the supported types.
   * Code {@code FutureOrPresent}, no arguments.
   *
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T extends Temporal> Validator<T> futureOrPresent() {
    return temporal(Clock::systemDefaultZone, c -> c >= 0, "FutureOrPresent", FUTURE_OR_PRESENT);
  }

  /**
   * Like {@link #futureOrPresent()}, with the current time read from the given clock.
   *
   * @param clock the clock that provides the current time
   * @param <T> the type of the value
   * @return the rule
   */
  public static <T extends Temporal> Validator<T> futureOrPresent(Clock clock) {
    return temporal(fixed(clock), c -> c >= 0, "FutureOrPresent", FUTURE_OR_PRESENT);
  }

  // --- helpers ---

  private static final String PAST_OR_PRESENT = "must be a date in the past or in the present";
  private static final String FUTURE_OR_PRESENT = "must be a date in the present or in the future";

  private static void checkBounds(int min, int max) {
    if (min < 0 || max < 0 || min > max) {
      throw new IllegalArgumentException("invalid bounds: min " + min + ", max " + max);
    }
  }

  private static boolean hasText(CharSequence s) {
    for (int i = 0; i < s.length(); i++) {
      if (!Character.isWhitespace(s.charAt(i))) {
        return true;
      }
    }
    return false;
  }

  private static boolean isEmpty(Object value) {
    return switch (value) {
      case CharSequence s -> s.isEmpty();
      case Collection<?> c -> c.isEmpty();
      case Map<?, ?> m -> m.isEmpty();
      default -> {
        if (value.getClass().isArray()) {
          yield Array.getLength(value) == 0;
        }
        throw new IllegalArgumentException(
            "notEmpty() does not support " + value.getClass().getName());
      }
    };
  }

  private static boolean isEmail(String s) {
    int at = s.lastIndexOf('@');
    if (at <= 0 || at == s.length() - 1) {
      return false;
    }
    String local = s.substring(0, at);
    String domain = s.substring(at + 1);
    return isEmailLocalPart(local) && isDomain(domain);
  }

  private static boolean isEmailLocalPart(String local) {
    if (local.length() > 64 || local.startsWith(".") || local.endsWith(".")) {
      return false;
    }
    if (local.contains("..")) {
      return false;
    }
    for (int i = 0; i < local.length(); i++) {
      char c = local.charAt(i);
      if (Character.isWhitespace(c) || Character.isISOControl(c) || c == '@' || c == '"') {
        return false;
      }
    }
    return true;
  }

  private static boolean isDomain(String domain) {
    if (domain.length() > 255) {
      return false;
    }
    String[] labels = domain.split("\\.", -1);
    if (labels.length < 2) {
      return false;
    }
    for (String label : labels) {
      if (label.isEmpty() || label.length() > 63 || label.startsWith("-") || label.endsWith("-")) {
        return false;
      }
      for (int i = 0; i < label.length(); i++) {
        char c = label.charAt(i);
        if (!Character.isLetterOrDigit(c) && c != '-') {
          return false;
        }
      }
    }
    return true;
  }

  private static <N extends Number> Validator<N> sign(
      IntPredicate test, String code, String message) {
    return check(n -> !isNaN(n) && test.test(signum(n)), code, message);
  }

  private static boolean isNaN(Number n) {
    return (n instanceof Double d && d.isNaN()) || (n instanceof Float f && f.isNaN());
  }

  private static int signum(Number n) {
    return switch (n) {
      case BigDecimal d -> d.signum();
      case BigInteger i -> i.signum();
      case Double d -> (int) Math.signum(d);
      case Float f -> (int) Math.signum(f);
      default -> Long.signum(n.longValue());
    };
  }

  private static Supplier<Clock> fixed(Clock clock) {
    Objects.requireNonNull(clock, "clock must not be null");
    return () -> clock;
  }

  private static <T extends Temporal> Validator<T> temporal(
      Supplier<Clock> clock, IntPredicate test, String code, String message) {
    return check(value -> test.test(compareToNow(value, clock.get())), code, message);
  }

  private static int compareToNow(Temporal value, Clock clock) {
    return switch (value) {
      case Instant i -> i.compareTo(clock.instant());
      case ZonedDateTime z -> z.toInstant().compareTo(clock.instant());
      case OffsetDateTime o -> o.toInstant().compareTo(clock.instant());
      case LocalDateTime d -> d.compareTo(LocalDateTime.now(clock));
      case LocalDate d -> d.compareTo(LocalDate.now(clock));
      case YearMonth m -> m.compareTo(YearMonth.now(clock));
      case Year y -> y.compareTo(Year.now(clock));
      default ->
          throw new IllegalArgumentException(
              "past/future rules do not support " + value.getClass().getName());
    };
  }
}
