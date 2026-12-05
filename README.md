# Vluent

[![Maven Central](https://img.shields.io/maven-central/v/io.github.drndivoje/vluent?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.drndivoje/vluent)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](https://opensource.org/licenses/MIT)
[![Java](https://img.shields.io/badge/Java-21-blue.svg)](https://openjdk.org/projects/jdk/21/)

> Composable, testable Java validation rules — without annotation hell or framework coupling.

---

## The problem

Real business rules are conditional, cross-field, and context-dependent.
They don't fit annotations, so they end up as if/else chains that cannot be tested or reused:

```java
if ("SELF_EMPLOYED".equals(app.employmentType()) && app.annualIncome() < 40_000) {
    return error("Self-employed income too low");
}
if (app.requestedAmount() > 100_000 && !app.isExistingCustomer() && app.creditScore() < 750) {
    return error("Large loan requires excellent credit");
}
```

You cannot test these rules individually. You cannot reuse them elsewhere.
Adding a new rule means finding the right place and hoping the ordering still holds.

## The solution

Vluent makes every validation rule an object and composes the rules with a fluent API:

```java
return Vluent.createValidation()
    .on(app.name(), NAME_PRESENT)
    .on(app.age(), LEGAL_AGE)
    .when(isSelfEmployed)
    .then(app, SELF_EMPLOYED_INCOME)
    .when(isLargeLoan.and(isExistingCustomer.not()))
    .then(app.creditScore(), EXCELLENT_CREDIT)
    .validate();
```

- Every rule is a named `Validator<T>` that can be tested on its own with a single value.
- Every condition is a `Precondition` that composes with `and()`, `or()` and `not()`.
- All rules in the chain are executed and all error messages are collected in one `ValidationResult`.

Vluent can be used in three ways:

- standalone, with the fluent API, in any layer of the application (see [Quick start](#quick-start));
- with field annotations, using `@ValidateWith` and `Vluent.scan(...)` (see [Annotating fields](#annotating-fields-with-validatewith));
- with Spring Boot, either through Bean Validation (JSR 303) with `@ValidateBeanWith` or as a
  Spring validator with `VluentSpringValidator` (see [Spring Boot](#spring-boot)).

---

## Installation

**Maven:**

```xml
<dependency>
  <groupId>io.github.drndivoje</groupId>
  <artifactId>vluent</artifactId>
  <version>0.0.5</version>
</dependency>
```

**Gradle:**

```groovy
implementation 'io.github.drndivoje:vluent:0.0.5'
```

> **Note:** this README describes the current development version (`0.0.6-SNAPSHOT`).
> In `0.0.5` the fluent chain is started with `Vluent.create()`; since `0.0.6-SNAPSHOT` it is
> started with `Vluent.createValidation()`.

Vluent requires Java 21 and has no transitive dependencies. Jakarta Bean Validation and Spring
are optional:

- add a Bean Validation provider (e.g. Hibernate Validator) only if you use `@ValidateBeanWith`;
- add `spring-context` only if you use `VluentSpringValidator`.

Spring Boot applications with `spring-boot-starter-validation` already have both.

---

## Quick start

### 1. Define validators

A validator implements `Validator<T>`. It can be a lambda, for example a named constant:

```java
static final Validator<Integer> LEGAL_AGE =
    age -> age >= 18
        ? ValidationResult.SUCCESS
        : ValidationResult.createError("Must be at least 18");

static final Validator<Double> MINIMUM_INCOME =
    income -> income >= 24_000
        ? ValidationResult.SUCCESS
        : ValidationResult.createError("Income below minimum threshold");
```

or a class:

```java
public class LegalAgeValidator implements Validator<Integer> {

  @Override
  public ValidationResult validate(Integer age) {
    return age >= 18
        ? ValidationResult.SUCCESS
        : ValidationResult.createError("Must be at least 18");
  }
}
```

A validator can be tested on its own:

```java
assertThat(LEGAL_AGE.validate(17).isSuccess()).isFalse();
```

### 2. Define preconditions

A precondition is a lambda that returns `boolean`. Preconditions are combined with `and()`,
`or()` and `not()`:

```java
Precondition isSelfEmployed = () -> "SELF_EMPLOYED".equals(user.employmentType());
Precondition isExistingCustomer = () -> user.isExistingCustomer();

Precondition isNewSelfEmployed = isSelfEmployed.and(isExistingCustomer.not());
```

### 3. Build and run the validation chain

```java
ValidationResult result = Vluent.createValidation()
    .on(user.name(), NAME_PRESENT)
    .on(user.income(), MINIMUM_INCOME)
    .when(isSelfEmployed.and(isExistingCustomer.not()))
    .then(user.income(), SELF_EMPLOYED_INCOME)
    .validate();

if (!result.isSuccess()) {
  List<String> errors = result.getErrors();
}
```

`NAME_PRESENT` is a `Validator<String>`; `MINIMUM_INCOME` and `SELF_EMPLOYED_INCOME` are
`Validator<Double>` instances defined as in step 1.

### Validating collections

```java
ValidationResult result = Vluent.createValidation()
    .applyValidatorToEach(order.items(), ITEM_IN_STOCK)
    .when(isInternational)
    .thenForEach(order.items(), ITEM_EXPORTABLE)
    .validate();
```

### Validating a value that is read later

Use the `Supplier` variant of `on(...)` when the value must be read at the time `validate()`
is called:

```java
ChainedValidator chain = Vluent.createValidation()
    .on(() -> account.balance(), NON_NEGATIVE);

ValidationResult result = chain.validate(); // account.balance() is called here
```

### Converting the result

```java
boolean valid = Vluent.createValidation()
    .on(user.age(), LEGAL_AGE)
    .validateAndConvert(ValidationResult::isSuccess);
```

---

## Annotating fields with `@ValidateWith`

`@ValidateWith` assigns one or more validator classes to a field (or a record component):

```java
public record User(
    String name,
    @ValidateWith(LegalAgeValidator.class) Integer age,
    @ValidateWith({IncomePresentValidator.class, MinimumIncomeValidator.class}) Double income) {}
```

`Vluent.scan(object)` creates a validation chain from these annotations. The returned
`ChainedValidator` can be extended with further steps before it is validated:

```java
ValidationResult result = Vluent.scan(user)
    .when(isSelfEmployed)
    .then(user.income(), SELF_EMPLOYED_INCOME)
    .validate();
```

Rules for `@ValidateWith`:

- Each validator class must have a public no-arg constructor. A new instance is created on every
  call to `scan(...)`. If there is no such constructor, `scan(...)` throws `IllegalStateException`.
- Only the fields declared in the object's own class are scanned. Fields inherited from
  superclasses are not scanned.
- The field values are read reflectively. When the application uses the Java module system, the
  package of the validated class must be opened to the module `io.github.drndivoje.vluent`.

---

## Spring Boot

Vluent integrates with Spring's `@Valid` in two ways. Both use the same Vluent `Validator<T>`,
so a rule written once works in Spring and standalone.

|                                     | JSR 303: `@ValidateBeanWith`                | Spring: `VluentSpringValidator`              |
|-------------------------------------|---------------------------------------------|----------------------------------------------|
| How it is wired                     | Annotation on the class                     | Registered in an `@InitBinder` method        |
| Works without Spring                | ✅ (any Bean Validation provider)            | ❌                                            |
| Validator can be a Spring bean      | ❌ (created via public no-arg constructor)   | ✅ (you create or inject it)                  |
| Error code of the reported error    | `ValidateBeanWith`                          | `Vluent`, or a custom code                   |
| Reported message                    | Each Vluent error message                   | Each Vluent error message                    |

In both cases a failure of a `@Valid @RequestBody` argument raises
`MethodArgumentNotValidException` (HTTP 400), together with the errors of standard annotations
such as `@NotBlank`. Each error message returned by the Vluent validator becomes one error.

### Option 1: Bean Validation (JSR 303) with `@ValidateBeanWith`

`@ValidateBeanWith` is a Bean Validation constraint that can be placed on a class or record. Its
`value` lists the Vluent validators that validate the whole object. Standard constraints such as
`@NotBlank` on the fields are validated as well.

```java
@ValidateBeanWith(AddressValidator.class)
public record Address(
    @NotBlank String street,
    @NotBlank String city,
    String zipCode,
    @NotBlank String country) {}

@PostMapping("/users/{name}/address")
public ResponseEntity<Address> addAddress(
    @PathVariable String name, @RequestBody @Valid Address address) {
  ...
}
```

The validator class must have a public no-arg constructor. It can use the full fluent API:

```java
public class AddressValidator implements Validator<Address> {

  @Override
  public ValidationResult validate(Address address) {
    Precondition isGermany = () -> "DE".equals(address.country());

    return Vluent.createValidation()
        .on(address.zipCode(), ZIP_CODE_PRESENT)
        .when(isGermany)
        .then(address.zipCode(), GERMAN_ZIP_CODE)
        .validate();
  }
}
```

The same annotation works outside Spring with any Bean Validation provider, e.g.
`jakarta.validation.Validator.validate(address)` with Hibernate Validator.

Details:

- All listed validators are executed. Every error message of every failed validator is reported
  as a separate constraint violation; the annotation's default `message` (`"Validation failed"`)
  is not used.
- The error messages are passed to the Bean Validation provider as message templates, so
  characters such as `{`, `}` and `$` are interpreted by its message interpolator.
- `groups` and `payload` are the standard Bean Validation attributes.

### Option 2: Spring validator with `VluentSpringValidator`

`VluentSpringValidator<T>` adapts a Vluent `Validator<T>` to Spring's
`org.springframework.validation.Validator`. Register it for the request body in an
`@InitBinder` method. The class itself needs no Vluent annotation:

```java
public record User(@NotBlank String name, LocalDate birthDate, double salary) {}

@RestController
@RequestMapping("/users")
public class UserController {

  @InitBinder("user")
  void initBinder(WebDataBinder binder) {
    binder.addValidators(new VluentSpringValidator<>(User.class, new UserValidator()));
  }

  @PostMapping
  public ResponseEntity<User> createUser(@RequestBody @Valid User user) {
    ...
  }
}
```

### Example application

The [example](example) folder contains a Spring Boot application that uses both options:
`/users` uses `VluentSpringValidator` and `/users/{name}/address` uses `@ValidateBeanWith`.
See its [README](example/README.md) for how to run it and try it with `curl`.

---

## License

MIT — see [LICENSE.md](LICENSE.md)
