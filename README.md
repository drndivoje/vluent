# Vluent

[![Build](https://github.com/drndivoje/vluent/actions/workflows/build.yml/badge.svg?branch=master)](https://github.com/drndivoje/vluent/actions/workflows/build.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.drndivoje/vluent?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.drndivoje/vluent)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](https://opensource.org/licenses/MIT)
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
        .field("name", LoanApplication::name, NOT_BLANK)
        .field("birthDate", LoanApplication::birthDate, LEGAL_AGE)
        .field("address", LoanApplication::address, ADDRESS)
        .when(IS_SELF_EMPLOYED.and(IS_EXISTING_CUSTOMER.negate()), rules -> rules
            .field("income", LoanApplication::income, SELF_EMPLOYED_INCOME))
        .build();

ValidationResult result = LOAN_APPLICATION.validate(application);
```

Every failed rule becomes a structured error with a path, a code and arguments:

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
- **Cross-field rules too.** A rule on the whole object can still point to one field.
- **Fits Spring Boot.** Plug it into `@Valid` as a Spring validator or a Bean Validation
  constraint.
- **No reflection, no dependencies.** Values are read through method references. Spring and
  Jakarta Validation are optional.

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

**1. Write rules.**

```java
static final Validator<LocalDate> LEGAL_AGE = birthDate ->
    !birthDate.isAfter(LocalDate.now().minusYears(18))
        ? valid()
        : invalid("age.min", "must be at least 18 years old", 18);

static final Validator<String> NOT_BLANK = s ->
    s != null && !s.isBlank() ? valid() : invalid("required", "must not be blank");
```

`valid()` and `invalid(...)` are static imports from `ValidationResult`. A code is optional:
`invalid("too young")` works too.

**2. Build a validator for your type.**

```java
static final Validator<Address> ADDRESS = Vluent.validator(Address.class)
    .field("street", Address::street, NOT_BLANK)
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

### Fields, nested objects and collections

```java
Vluent.validator(User.class)
    // a property: errors appear under "birthDate"
    .field("birthDate", User::birthDate, LEGAL_AGE)
    // a nested object: errors of ADDRESS appear as "address.zipCode"
    .field("address", User::address, ADDRESS)
    // list elements: errors appear as "emails[1]" (for a Set, under "roles")
    .each("emails", User::emails, EMAIL)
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
        .field("taxId", User::taxId, NOT_BLANK))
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
NOT_BLANK.and(MAX_100)                  // run both, report all errors
NOT_BLANK.andThen(EMAIL_FORMAT)         // check the format only if the value is not blank
EMAIL_FORMAT.withCode("email.invalid")  // replace the error code
NOT_BLANK.withMessage("Please enter your name")
IS_ADMIN.invert().withCode("role.admin").withMessage("must not be an admin")
```

### Behaviour worth knowing

- All rules run, in the order they were added; the result contains the errors of all of them.
- A validator built with `Vluent.validator(...)` treats a `null` object as valid (the Bean
  Validation convention), so optional nested objects need no special handling. A `null` property
  is passed to its validator as is.
- Exceptions thrown by rules are not caught: they indicate a bug, not an invalid value.
- Built validators are immutable and thread-safe. Adding rules to the builder after `build()` does
  not change them.

## Spring Boot

**Option 1 — Spring validator.** Full error codes and arguments; the validator can be a Spring
bean.

```java
@InitBinder("user")
void initBinder(WebDataBinder binder) {
  binder.addValidators(new VluentSpringValidator<>(User.class, userValidator));
}

@PostMapping("/users")
ResponseEntity<User> create(@RequestBody @Valid User user) { ... }
```

**Option 2 — Bean Validation.** One annotation, works with any Bean Validation provider. Errors
keep their path and message. The annotation needs a class, so expose the validator with
`DelegatingValidator`:

```java
public class AddressValidator extends DelegatingValidator<Address> {
  public AddressValidator() {
    super(ADDRESS);
  }
}

@ValidateBeanWith(AddressValidator.class)
public record Address(@NotBlank String street, String zipCode, @NotBlank String country) {}
```

Either way, Vluent errors become Spring field errors next to `@NotBlank` and friends. With a
small `@RestControllerAdvice` (see the example) the response looks like this:

```json
{
  "status": 400,
  "errors": [
    { "field": "birthDate", "code": "age.min",  "message": "must be at least 18 years old" },
    { "field": "firstName", "code": "NotBlank", "message": "must not be blank" }
  ]
}
```

See the [example application](example) for a runnable Spring Boot app.

## License

MIT — see [LICENSE.md](LICENSE.md)
