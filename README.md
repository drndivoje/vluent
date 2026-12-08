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

Vluent turns each rule into a named `Validator<T>` and lets you compose them:

```java
ValidationResult result = Vluent.createValidation()
    .on("name", app.name(), NOT_BLANK)
    .on("birthDate", app.birthDate(), LEGAL_AGE)
    .when(isSelfEmployed.and(isExistingCustomer.not()))
    .then("income", app.income(), SELF_EMPLOYED_INCOME)
    .on("address", app.address(), ADDRESS)
    .validate();
```

Every failed rule becomes a structured error with a path, a code and arguments:

```
birthDate        age.min   must be at least 18 years old   [18]
address.zipCode  zip.de    German zip code must have 5 digits   [5]
```

## Why Vluent

- **Rules are plain objects.** A rule is a lambda or a class. Test it with one value:
  `LEGAL_AGE.validate(LocalDate.now())`.
- **Conditions read like the policy.** `when(isSelfEmployed.and(isNew)).then(...)`.
- **Errors point to the field.** Paths, codes and arguments — the same model as Spring's
  `FieldError`, so `messages.properties` and `ProblemDetail` responses just work.
- **Cross-field rules too.** A rule on the whole object can still point to one field.
- **Fits Spring Boot.** Plug it into `@Valid` as a Spring validator or a Bean Validation
  constraint.
- **No dependencies.** Spring and Jakarta Validation are optional.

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

**2. Compose them.**

```java
Precondition isGermany = () -> "DE".equals(address.country());

ValidationResult result = Vluent.createValidation()
    .on("street", address.street(), NOT_BLANK)
    .when(isGermany)
    .then("zipCode", address.zipCode(), GERMAN_ZIP_CODE)
    .validate();
```

**3. Use the result.**

```java
if (!result.isValid()) {
  for (ValidationError error : result.getErrors()) {
    // error.path(), error.code(), error.message(), error.args()
  }
}
```

### More

```java
// nested objects: errors of ADDRESS appear as address.zipCode
.on("address", user.address(), ADDRESS)

// lists: errors appear as emails[1]
.onEach("emails", user.emails(), EMAIL)

// a rule on the whole object that points to one field
invalid("date.order", "must be after the start date").at("endDate")

// annotations instead of a chain: errors appear under the field name
record User(@ValidateWith(LegalAgeValidator.class) LocalDate birthDate) {}
Vluent.scan(user).validate();
```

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
keep their path and message.

```java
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
