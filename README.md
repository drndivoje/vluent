# Vluent

[![Build](https://github.com/drndivoje/vluent/actions/workflows/build.yml/badge.svg?branch=master)](https://github.com/drndivoje/vluent/actions/workflows/build.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.drndivoje/vluent?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.drndivoje/vluent)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](https://opensource.org/licenses/MIT)
[![Javadoc](https://javadoc.io/badge2/io.github.drndivoje/vluent/javadoc.svg)](https://javadoc.io/doc/io.github.drndivoje/vluent)
[![Java](https://img.shields.io/badge/Java-21-blue.svg)](https://openjdk.org/projects/jdk/21/)

> Business validation rules as small, testable Java objects — composed with a fluent API,
> reported as field errors your API clients understand.

Annotations are great for `@NotBlank`. They are not great for *"if the customer is
self-employed and new, the income must be at least 40,000"*. Those rules usually end up as
`if`/`else` blocks that nobody can test or reuse.

Vluent turns each rule into a named `Validator<T>` and lets you compose them into a validator
for your type:

```java
static final Validator<LoanApplication> LOAN_APPLICATION =
    Vluent.validator(LoanApplication.class)
        .field("name", LoanApplication::name, notBlank())
        .field("email", LoanApplication::email, notBlank().andThen(email()))
        .field("birthDate", LoanApplication::birthDate, LEGAL_AGE)
        .field("address", LoanApplication::address, ADDRESS)
        .when(IS_SELF_EMPLOYED.and(IS_EXISTING_CUSTOMER.negate()), rules -> rules
            .field("income", LoanApplication::income, SELF_EMPLOYED_INCOME))
        .build();

ValidationResult result = LOAN_APPLICATION.validate(application);
```

Common checks like `notBlank()` and `email()` are built in; business rules like `LEGAL_AGE` are
your own one-liners. Every failed rule becomes a structured error with a path, a code and arguments:

```
birthDate        age.min   must be at least 18 years old   [18]
address.zipCode  zip.de    German zip code must have 5 digits   [5]
```

## Why Vluent

- **Rules are plain objects.** A rule is a lambda or a class. Test it with one value:
  `LEGAL_AGE.validate(LocalDate.now())`.
- **Define once, reuse everywhere.** A validator is built once per type, is immutable and
  thread-safe, and can be nested in other validators.
- **Conditions read like the policy.** `when(isSelfEmployed.and(isNew), rules -> ...)`.
- **Errors point to the field.** Paths, codes and arguments — the same model as Spring's
  `FieldError`, so `messages.properties` and API error responses can use them directly.
- **Works with Bean Validation, not against it.** Keep `@NotBlank` for the simple checks. In Spring
  Boot, declare a `Validator<User>` bean and `@Valid User` runs both, into one set of errors.
- **No reflection, no required dependencies.** Values are read through method references.

### Vluent and the alternatives

|                              | Vluent                                         | Bean Validation (Hibernate Validator)                | YAVI                                                  | Spring `Validator`                          |
|------------------------------|------------------------------------------------|------------------------------------------------------|-------------------------------------------------------|---------------------------------------------|
| Style                        | fluent, typed (method references)              | annotations                                          | fluent, typed (method references)                     | imperative (`errors.rejectValue(...)`)      |
| Conditional rules            | `when(predicate, rules -> ...)`                | groups, group sequence providers or a custom class-level constraint | `constraintOnCondition`, also with an external context | your own `if`                             |
| Cross-field rules            | `rule(...)` + `at("field")`                    | custom class-level constraint                        | `constraintOnTarget`                                  | your own code                               |
| Error code + arguments       | ✔ code and positional arguments                | message template; Spring derives codes and arguments | ✔ message key and arguments                           | ✔ codes and arguments                       |
| Nested and list paths        | ✔ `address.zipCode`, `emails[1]`               | ✔ with `@Valid` cascading                            | ✔ `nest`, `forEach`                                   | manual (`pushNestedPath`)                   |
| Reflection                   | none                                           | yes                                                  | none                                                  | for field access (`BeanWrapper`)            |
| Required dependencies        | none                                           | the API and a provider                               | none                                                  | Spring Framework                            |
| Spring MVC `@Valid`          | ✔ starter: validator beans apply automatically | ✔ built into Spring Boot                             | adapters (`violations.apply(result::rejectValue)`), wired by hand | ✔ registered per controller (`@InitBinder`) |
| Same errors as `@NotBlank`¹  | ✔ same `BindingResult`, same codes             | —                                                    | not documented                                        | ✔ same `BindingResult`                      |
| Built-in rules               | ~20 common ones (see [Built-in rules](#built-in-rules)) | the standard constraints plus Hibernate's extras | an extensive set (strings, numbers, dates, collections, `uuid`, `url`, `luhn`, ...) | none (`ValidationUtils.rejectIfEmpty`)      |
| Minimum Java                 | 21                                             | 17 (Hibernate Validator 9)                           | 21 (0.18), 8 (0.17)                                   | 17 (Spring Framework 6)                     |

¹ Whether the library's errors end up in the same Spring `BindingResult` as the Bean Validation
annotations of the same object, so that one response lists both.

Checked in December 2026 against Hibernate Validator 9.1, YAVI 0.18.3 and Spring Framework 7.1.
[Open an issue](https://github.com/drndivoje/vluent/issues) if something is out of date.

**Use it together with Bean Validation.** Vluent doesn't replace `@NotBlank`, `@Size` or
`@Email`; keep them where they fit. Vluent is for the rules annotations can't express well:
conditions, cross-field rules, and rules that need a repository or a service. Its built-in rules
use the Bean Validation names as error codes, so both kinds of errors look the same to your API
clients.

### When not to use Vluent

- **Annotations already cover your rules.** For a DTO with `@NotBlank` and `@Size`, Vluent adds
  nothing.
- **You want one library to replace Bean Validation completely.** YAVI has many more built-in
  constraints and supports a validation context; it is the more complete standalone choice.
- **You are on Java 17 or older.** Vluent needs Java 21.
- **You use Spring WebFlux or method validation** (`@Validated` on services). The starter covers
  Spring MVC `@Valid` arguments only, so far.
- **You need a stable API today.** Vluent is at version 0.0.x, and its API may still change before
  1.0.

## Installation

```xml
<dependency>
  <groupId>io.github.drndivoje</groupId>
  <artifactId>vluent</artifactId>
  <version>0.0.6</version>
</dependency>
```

```groovy
implementation 'io.github.drndivoje:vluent:0.0.6'
```

Requires Java 21.

## Quick start

**1. Write your business rules.** Common checks are built in (see [Built-in rules](#built-in-rules));
write the rules that are specific to your domain:

```java
static final Validator<LocalDate> LEGAL_AGE = birthDate ->
    !birthDate.isAfter(LocalDate.now().minusYears(18))
        ? valid()
        : invalid("age.min", "must be at least 18 years old", 18);

static final Validator<String> GERMAN_ZIP_CODE =
    check(zip -> zip.matches("\\d{5}"), "zip.de", "German zip code must have 5 digits", 5);
```

`valid()` and `invalid(...)` are static imports from `ValidationResult`, `check(...)` from
`Rules`. A code is optional: `invalid("too young")` works too.

**2. Build a validator for your type.**

```java
static final Validator<Address> ADDRESS = Vluent.validator(Address.class)
    .field("street", Address::street, notBlank())
    .when(address -> "DE".equals(address.country()), rules -> rules
        .field("zipCode", Address::zipCode, GERMAN_ZIP_CODE))
    .build();
```

Build it once and keep it in a `static final` field (or a Spring bean).

**3. Validate and use the result.**

```java
ValidationResult result = ADDRESS.validate(address);

if (!result.isValid()) {
  for (ValidationError error : result.getErrors()) {
    // error.path(), error.code(), error.message(), error.args()
  }
}
```

## Guide

### Built-in rules

`import static io.github.drndivoje.vluent.api.Rules.*;`

| Rule                                                       | For                                                 | Code                     | Args           |
|------------------------------------------------------------|-----------------------------------------------------|--------------------------|----------------|
| `notNull()`                                                | any value                                           | `NotNull`                |                |
| `notBlank()`                                               | strings                                             | `NotBlank`               |                |
| `notEmpty()`                                               | strings, collections, maps, arrays                  | `NotEmpty`               |                |
| `length(min, max)`, `minLength(min)`, `maxLength(max)`     | strings                                             | `Size`                   | `[min, max]`   |
| `matches(regex)`                                           | strings                                             | `Pattern`                | `[regex]`      |
| `email()`                                                  | strings                                             | `Email`                  |                |
| `oneOf(values...)`                                         | any value                                           | `OneOf`                  | `[values]`     |
| `min(value)`, `max(value)`                                 | numbers, dates, any `Comparable`                    | `Min`, `Max`             | `[value]`      |
| `between(min, max)`                                        | numbers, dates, any `Comparable`                    | `Range`                  | `[min, max]`   |
| `positive()`, `positiveOrZero()`                           | numbers                                             | `Positive`, `PositiveOrZero` |            |
| `negative()`, `negativeOrZero()`                           | numbers                                             | `Negative`, `NegativeOrZero` |            |
| `past()`, `pastOrPresent()`, `future()`, `futureOrPresent()` | `LocalDate`, `LocalDateTime`, `Instant`, `ZonedDateTime`, `OffsetDateTime`, `YearMonth`, `Year` | `Past`, `PastOrPresent`, `Future`, `FutureOrPresent` | |
| `check(predicate, code, message, args...)`                 | any value: your own one-line rule                   | yours                    | yours          |

- **`null` is valid** for every rule except `notNull()`, as in Bean Validation. Make a value
  required with `notNull().andThen(...)` or `notBlank()`.
- **Codes are the Bean Validation constraint names**, so a Vluent `notBlank()` error and a
  `@NotBlank` error resolve the same `messages.properties` key (`NotBlank=...`).
- `min(18)` validates `Integer` values; use `min(18L)` for `Long`.
- The date rules read the system clock when they run; pass a `Clock` (`past(clock)`) for tests.
- `email()` is a simple, regex-free format check. It cannot tell whether the address exists.
- Not included on purpose: credit cards, URLs, IBANs and other domain formats. Write them with
  `check(...)`:

```java
Validator<String> NO_SPACES = check(s -> !s.contains(" "), "no.spaces", "must not contain spaces");
```

### Fields, nested objects and collections

```java
Vluent.validator(User.class)
    // a property: errors appear under "birthDate"
    .field("birthDate", User::birthDate, LEGAL_AGE)
    // a nested object: errors of ADDRESS appear as "address.zipCode"
    .field("address", User::address, ADDRESS)
    // list elements: errors appear as "emails[1]" (for a Set, under "roles")
    .each("emails", User::emails, email())
    .build();
```

### Conditions

`when` takes a `Predicate` on the validated object and a block of rules that apply only if it is
true. Combine conditions with `and`, `or` and `negate`; blocks can be nested.

```java
Predicate<User> isSelfEmployed = User::selfEmployed;

Vluent.validator(User.class)
    .when(isSelfEmployed.and(User::isNewCustomer), rules -> rules
        .field("income", User::income, MIN_INCOME)
        .field("taxId", User::taxId, notBlank()))
    .build();
```

### Cross-field rules

`rule` validates the whole object. Use `at` to report the error on one property:

```java
Vluent.validator(Booking.class)
    .rule(booking -> booking.end().isAfter(booking.start())
        ? valid()
        : invalid("date.order", "must be after the start date").at("end"))
    .build();
```

### Combining and customising rules

```java
notBlank().and(maxLength(100))       // run both, report all errors
notBlank().andThen(email())          // check the format only if the value is not blank
notNull().andThen(past())            // a required date in the past
min(18).withCode("age.min")          // replace the error code
notBlank().withMessage("Please enter your name")
IS_ADMIN.invert().withCode("role.admin").withMessage("must not be an admin")
```

## Spring Boot

Add the starter instead of `vluent`; it brings `vluent` with it. It is tested with Spring Boot 3.5
and 4.1:

```xml
<dependency>
  <groupId>io.github.drndivoje</groupId>
  <artifactId>vluent-spring-boot-starter</artifactId>
  <version>0.0.6</version>
</dependency>
```

**Declare a validator bean. That's it.** Every `Validator<T>` bean runs for `@Valid` arguments of
type `T`, next to `@NotBlank` and the other Bean Validation annotations. No `@InitBinder` needed.
Because it is a bean, a validator can use other beans:

```java
@Configuration
class ValidationConfig {

  @Bean
  Validator<User> userValidator(UserRepository users) {
    return Vluent.validator(User.class)
        .field("birthDate", User::birthDate, notNull().andThen(LEGAL_AGE))
        .field("email", User::email, check(email -> !users.existsByEmail(email),
            "email.taken", "is already registered"))
        .build();
  }
}

@PostMapping("/users")
ResponseEntity<User> create(@RequestBody @Valid User user) { ... }
```

The validated type comes from the bean's declaration, `Validator<User>` here; a class
`implements Validator<User>` annotated with `@Component` works too. If the type can't be
determined, e.g. for a raw `Validator`, the application fails to start with a clear message.
Several validators for the same type all run, in `@Order` order, and a validator also applies to
subtypes.

**Problem details (optional).** With `vluent.web.problem-details.enabled=true`, invalid `@Valid`
arguments are answered with an RFC 9457 problem detail. It covers Vluent and Bean Validation
errors alike, and messages are resolved through your `messages.properties` with the request's
locale:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/users",
  "errors": [
    { "field": "birthDate", "code": "age.min",  "message": "must be at least 18 years old" },
    { "field": "firstName", "code": "NotBlank", "message": "must not be blank" }
  ]
}
```

| Property                             | Default | Description                                               |
|--------------------------------------|---------|-----------------------------------------------------------|
| `vluent.web.enabled`                 | `true`  | Apply `Validator<T>` beans to `@Valid` arguments.          |
| `vluent.web.problem-details.enabled` | `false` | Return validation errors as problem details (see above).  |

**Bean Validation (`@ValidateBeanWith`).** For validation outside of controllers, e.g.
`jakarta.validation.Validator#validate` or JPA, annotate the class. With the starter, the
validator class can be a Spring bean or take beans in its constructor:

```java
public class AddressValidator extends DelegatingValidator<Address> {
  public AddressValidator() {
    super(ADDRESS);
  }
}

@ValidateBeanWith(AddressValidator.class)
public record Address(@NotBlank String street, String zipCode, @NotBlank String country) {}
```

Errors keep their path and message; their codes and arguments are lost, because a Bean Validation
constraint violation cannot carry them. Don't use both a `Validator<Address>` bean and
`@ValidateBeanWith` on `Address`: in Spring MVC the rules would run twice (the starter logs a
warning).

**What the starter covers.** Spring MVC (servlet) controllers with `@Valid` arguments, and
`@ValidateBeanWith` wherever Bean Validation runs. Not covered yet: Spring WebFlux, and method
validation (`@Validated` on services).

**Without Spring Boot.** In a plain Spring MVC application, register the adapter yourself:

```java
@InitBinder("user")
void initBinder(WebDataBinder binder) {
  binder.addValidators(new VluentSpringValidator<>(User.class, USER));
}
```

See the [example application](example) for a runnable Spring Boot app.

## Design notes

- **All rules run.** A validator runs its rules in the order they were added and reports the
  errors of all of them. Use `andThen` to stop at the first failing check of one value.
- **`null` is valid by default.** A validator built with `Vluent.validator(...)` treats a `null`
  object as valid, and so do all built-in rules except `notNull()` (the Bean Validation
  convention). Optional nested objects need no special handling. A `null` property is passed to
  its validator as is.
- **Exceptions are not swallowed.** An exception thrown by a rule indicates a bug, not an invalid
  value, so it propagates. It never becomes an error message sent to a client.
- **Immutable and thread-safe.** Built validators and built-in rules can be shared freely. Adding
  rules to a builder after `build()` doesn't change the validators already built.
- **No reflection.** Values are read through method references. The core has no required
  dependencies; Spring and Jakarta Validation are optional and only needed for the integrations.

## License

MIT — see [LICENSE.md](LICENSE.md)
