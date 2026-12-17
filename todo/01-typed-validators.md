# 01 — Reusable, typed validators

**Priority:** highest. Do this first. Topics 03 and 04 build on it, and topic 02 describes it.

## Status: implemented (0.0.6, unreleased)

Decisions taken during implementation:

- **Entry point:** `Vluent.validator(Class<T>)` only, returning `ValidatorBuilder<T>`.
- **Step methods:** `field(path, getter, validator)`, `each(path, getter, validator)`,
  `rule(validator)`, `when(predicate, rules -> ...)`. `when` supports the block form only.
- **Null root:** the built validator treats `null` as **valid**. This differs from the
  recommendation in 1.5: throwing would break `field("address", User::address, ADDRESS)` whenever
  the address is optional. It is also the Bean Validation convention that topic 03 follows.
- **A `null` collection** in `each` is treated as empty.
- **Exceptions** propagate, in the new API and in the deprecated chain API. A `null` result throws
  `NullPointerException` with the validator's class name.
- **`invert()`** now uses the message `"Inverted validation failed"`. Customise it with
  `withCode` / `withMessage`.
- **Base class** for annotations: `DelegatingValidator<T>`.
- **Removed** (instead of deprecating them first, because the project is still at 0.0.x):
  `createValidation`, `ChainedValidator`, `PreconditionValidation`, `Precondition`, `scan` and
  `@ValidateWith`, together with the internal `Chain`, `Step`, `PreconditionValidator` and
  `AnnotationResolution`. The migration table is in `CHANGELOG.md`.
- **Resolved limitation:** `and`, `andThen`, `withCode`, `withMessage` and `invert` are generic
  (`<U extends T> Validator<U>`), so `notNull().andThen(past())` and
  `Validator<String> NAME = notBlank().withMessage("...")` compile (done with topic 03).

## Problem

Today a validation chain is bound to one object instance:

```java
public ValidationResult validate(User user) {
  return Vluent.createValidation()
      .on("birthDate", user.birthDate(), REQUIRED)   // value captured now
      .on("birthDate", user.birthDate(), LEGAL_AGE)
      .validate();
}
```

As a result:

- The chain is rebuilt for every object. Users can't define "the validator for `User`" once.
- A chain is not a `Validator<T>`, so it can't be nested, reused, passed to `VluentSpringValidator`,
  or unit-tested as one object.
- Every user writes the same wrapper class (`UserValidator implements Validator<User>` that builds
  a chain inside `validate`). The example app does exactly this.
- `Precondition` is a `Supplier<Boolean>`. It can't see the validated object, it boxes, and a
  `null` crashes with a `NullPointerException` when unboxed.
- `when(...).then(...)` applies to only one step, but reads as if it opened a block.

Competing libraries (YAVI, FluentValidation in .NET) define a validator once per type, using getters.
A professional developer will expect the same.

## Target API (proposal)

```java
static final Validator<User> USER = Vluent.validator(User.class)   // or Vluent.<User>validator()
    .field("name", User::name, NOT_BLANK)
    .field("birthDate", User::birthDate, REQUIRED.andThen(LEGAL_AGE))
    .each("emails", User::emails, EMAIL)
    .field("address", User::address, ADDRESS)          // nested: errors become address.zipCode
    .when(User::isSelfEmployed, rules -> rules
        .field("income", User::income, MIN_INCOME)
        .field("taxId", User::taxId, NOT_BLANK))
    .rule(END_AFTER_START)                             // whole-object rule
    .build();

ValidationResult result = USER.validate(user);
```

Design principles:

- `build()` returns a plain `Validator<T>`: immutable, thread-safe, safe to keep in a
  `static final` field.
- No reflection. Values are read through method references.
- A condition is a `Predicate<T>` on the validated object, and it opens an explicit block (a
  lambda), so it's clear which rules it covers.

## Tasks

### 1.1 Settle on the API names

- [x] Choose the entry point: `Vluent.validator(Class<T>)` (reads well, helps type inference) and/or
      `Vluent.<T>validator()`. Recommendation: provide `validator(Class<T>)` only.
- [x] Name the builder type, e.g. `ValidatorBuilder<T>` (public, in `api`).
- [x] Choose the step method names. Proposal: `field`, `each`, `rule`, `when`. Write each candidate
      into a short README example and pick the one that reads like the business rule.
- [x] Decide whether `when` also supports a single step (`when(pred).field(...)`). Recommendation:
      block form only, to avoid the current ambiguity.
- [x] Write the decision down in this file before coding.

### 1.2 Implement the builder

- [x] `ValidatorBuilder<T>` holds an ordered list of internal rules:
      `Rule<T>(String path, Function<T, V> extractor, Validator<V> validator)`.
- [x] `field(path, extractor, validator)`.
- [ ] **Not done:** `field(extractor, validator)` without a path. An empty path does the same.
- [x] `each(path, extractor, validator)` for `Collection<V>`, reusing today's index logic
      (`emails[1]` for lists, the plain path for other collections). Treat a `null` collection as
      empty and document it.
- [x] `rule(Validator<T>)` for whole-object and cross-field rules (they use `.at("endDate")`).
- [x] `build()` copies the list into an immutable validator. Later changes to the builder must not
      affect validators already built (add a test for this).
- [x] Reuse `ValidationError.under` / `ValidationResult.at` for path combination. No new path logic.

### 1.3 Conditions

- [x] `when(Predicate<T> condition, Consumer<ValidatorBuilder<T>> rules)`: the nested rules run only
      if the condition is true for the validated object.
- [ ] **Not done, on purpose:** no use case yet; `Predicate.negate()` covers it. Add `otherwise(...)` / `unless(...)` only if a real use case needs it (keep the API small).
- [x] Decide what happens to `Precondition`: keep it for the instance API (1.7), or deprecate it in
      favour of `Predicate<T>`, which already has `and`/`or`/`negate`.
      Recommendation: deprecate it.
- [x] Make sure nested `when` blocks work.

### 1.4 Validator composition (`Validator` interface)

- [x] `default Validator<T> and(Validator<? super T> other)` runs both and collects all errors.
- [x] `default Validator<T> andThen(Validator<? super T> other)` runs `other` only if this one is
      valid (fail-fast, e.g. "required, then format").
- [ ] **Not done:** optional, `field(...)` covers it. `default <R> Validator<R> on(Function<R, T> extractor)` (optional) adapts a validator to a
      parent type.
- [x] `withCode(String)` / `withMessage(String)` decorators that rewrite the errors' code or message.
      Topic 03 needs these.
- [x] Fix `invert()`: its default message contains the value, which can put personal data into
      messages and logs. Use a neutral message and require/allow a code.
- [ ] **Moved to topic 03** (`Rules.check`). Add static factories `Validator.valid()` / `Validator.of(Predicate<T>, code, message)` if they
      aren't covered by topic 03 (`Rules.check`).

### 1.5 Exception and null policy (decide once, document everywhere)

- [x] **Exceptions:** stop converting every exception into a validation error (`Step.execute`
      today). A `NullPointerException` in a rule is a bug: let it propagate. It must not become a
      400 response that echoes `e.getMessage()` to the client.
      Apply the same policy to the old chain API.
- [x] **A validator returning `null`:** throw `NullPointerException` with the validator's class name
      (fail loudly).
- [x] **Null values:** validators receive `null` as-is. Document the convention that built-in rules
      treat `null` as valid, except `notNull()` (the Bean Validation convention; see topic 03).
- [x] **Null root object:** `USER.validate(null)` either throws `NullPointerException` or returns a
      single error. Recommendation: throw.
- [x] **Extractor returning `null` for a nested object:** the nested validator receives `null`.
      Document it and test it.

### 1.6 Make typed validators usable from annotations

`@ValidateBeanWith(UserValidator.class)` needs a class with a public no-argument constructor, but
a built validator is usually a `static final` field.

- [x] Add a small public base class so that a built validator can be exposed as a class:
      ```java
      public class UserValidator extends DelegatingValidator<User> {
        public UserValidator() { super(USER); }
      }
      ```
      (Name to be decided: `DelegatingValidator`, `ValidatorAdapter`, ...)
- [x] Add a test with Hibernate Validator using such a class.

### 1.7 Decide the fate of the existing APIs

- [x] `Vluent.createValidation()` / `ChainedValidator` (instance chain): keep it as the "ad hoc"
      API, or deprecate it. Recommendation: deprecate it in the next release and remove it before
      1.0. Two ways to do the same thing hurt the "intuitive API" goal.
- [x] **Done (deprecated);** the "if they are kept" part does not apply: `Vluent.scan` / `@ValidateWith`: they rely on reflection, `setAccessible` and per-call
      instantiation, don't scan superclasses, and don't check validator types against field types.
      Recommendation: deprecate them. Typed validators replace them.
      If they are kept: cache validator instances per class, scan superclasses, and check that the
      validator's type parameter is compatible with the field type.
- [x] Remove the duplicated instantiation code (`Util.createValidatorInstance` vs
      `AnnotationResolution.createValidatorInstance`).

### 1.8 Tests

- [x] **Done:** `ValidatorBuilderTest`. Port the scenarios of `VluentTest` to the typed API (paths, nested, lists, sets, conditions,
      cross-field `at`).
- [x] Builder immutability after `build()`.
- [x] Thread-safety smoke test (one validator, many threads).
- [x] `and` / `andThen` semantics, including the error order.
- [x] The null and exception policies from 1.5.
- [x] Generics compile checks: `Validator<Object>` / `Validator<CharSequence>` can be used for a
      `String` field (use `? super V` in signatures).

### 1.9 Docs and example

- [x] Javadoc with examples on `Vluent.validator`, `ValidatorBuilder` and the new `Validator`
      methods.
- [x] Rewrite the README quick start around typed validators.
- [x] Migrate `example/` (`UserValidator`, `AddressValidator`) to the typed API.
- [x] Add a migration note in the changelog for users of `createValidation()`.

## Done when

- `Validator<User> USER = Vluent.validator(User.class)....build();` works for fields, lists,
  nested objects, conditions and cross-field rules, with the same error paths as today.
- The built validator plugs into `VluentSpringValidator` and `@ValidateBeanWith` (through 1.6)
  without extra code.
- Exception and null behaviour is documented and tested.
- The core still has zero required dependencies.
