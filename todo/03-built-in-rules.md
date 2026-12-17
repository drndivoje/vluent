# 03 — A small set of built-in rules

**Priority:** second. It depends on topic 01: the null policy (1.5) and the
`and`/`andThen`/`withCode`/`withMessage` methods (1.4).

## Status: implemented (0.0.6, unreleased)

Decisions taken during implementation:

- **One class, `Rules`** (option A), with `import static ...Rules.*`.
- **Changed later:** `notBlank()` and `notEmpty()` also reject `null`, like `@NotBlank` and
  `@NotEmpty`.
- **`null` is valid** for every other rule except `notNull()`, including `check(...)`: its predicate
  never receives `null`.
- **Codes** are the Bean Validation names (`NotNull`, `NotBlank`, `NotEmpty`, `Size`, `Pattern`,
  `Email`, `Min`, `Max`, `Positive`, `PositiveOrZero`, `Negative`, `NegativeOrZero`, `Past`,
  `PastOrPresent`, `Future`, `FutureOrPresent`), plus `OneOf` and `Range`, which have no standard
  constraint. A test checks that a Vluent `notBlank()` and a `@NotBlank` error resolve the same
  `messages.properties` key through Spring.
- **Args** are the rule parameters (`Size` → `[min, max]`; `minLength` → `[min, Integer.MAX_VALUE]`,
  `maxLength` → `[0, max]`). They are not indexed like Spring's Bean Validation args, which start
  with the field name. This is documented in the `Rules` Javadoc.
- **Generics:** string rules are `<S extends CharSequence> Validator<S>`, comparables
  `<C extends Comparable<? super C>>`, numbers `<N extends Number>`, dates `<T extends Temporal>`.
  To make chaining work with these, `Validator.and/andThen/withCode/withMessage/invert` became
  generic as well (see topic 01).
- **`notEmpty()`** is one runtime-dispatched rule (strings, collections, maps, arrays). An
  unsupported type throws `IllegalArgumentException` at validation time.
- **`size(...)` for collections** was left out.
- **`email()`** has no regex: it splits on the last `@`, checks the local part (at most 64 chars,
  no whitespace, no leading or trailing dot or `..`) and requires at least two domain labels of
  letters, digits and hyphens. Quoted local parts and IP domains are rejected. A test checks that
  it is fast on pathological input.
- **Date rules** support `LocalDate`, `LocalDateTime`, `Instant`, `ZonedDateTime`,
  `OffsetDateTime`, `YearMonth` and `Year`. Other `Temporal`s throw `IllegalArgumentException`.
  The default clock is read at validation time; there are `Clock` overloads for tests.
- **Number sign rules** reject `NaN`.

## Problem

Every user starts by writing `NOT_BLANK`, `REQUIRED`, `min`, `max`, `pattern` and `size`. The README
and the example app do exactly that. The first five minutes with the library feel like boilerplate,
and every project ends up with different codes and messages for the same checks.

## Goal

Ship a **small** set of common rules: enough that most fields need no custom code. Business rules
stay custom; this is not meant to copy all of Bean Validation. Zero dependencies, and no
reflection.

```java
import static io.github.drndivoje.vluent.api.Rules.*;

Vluent.validator(User.class)
    .field("name", User::name, notBlank().and(maxLength(100)))
    .field("age", User::age, between(18, 130))
    .field("email", User::email, notBlank().andThen(email()))
    .field("country", User::country, oneOf("DE", "AT", "CH"))
    .build();
```

## Design decisions (take these first)

### 3.1 Where the rules live

- [x] Option A: one class, `Rules`, with static factories. It's easy to find with one static import
      and IDE autocomplete.
- [ ] **Rejected:** Option B: grouped classes (`Strings`, `Numbers`, `Collections`, `Dates`).
- [x] Recommendation: **A**, while the set stays small (fewer than ~25 methods).

### 3.2 Null semantics

- [x] Every rule except `notNull()` (and, since a later change, `notBlank()` and `notEmpty()`) treats `null` as **valid**, the same convention as Bean
      Validation. This lets rules be combined freely: `notNull().andThen(email())`.
- [x] Document it in the `Rules` class Javadoc and on every method (`{@code null} is valid`).

### 3.3 Error codes, args and messages

- [x] Use the **Bean Validation constraint names as codes**: `NotNull`, `NotBlank`, `NotEmpty`,
      `Size`, `Min`, `Max`, `Pattern`, `Email`, `Past`, `Future`, ...
      Reason: these are the codes Spring already produces for `@NotBlank` and friends. Existing
      `messages.properties` entries and frontend error handling then work for Vluent errors too,
      and mixed Bean Validation + Vluent responses look consistent.
- [x] Args are the rule parameters in a fixed, documented order, e.g. `Size` → `[min, max]` and
      `Min` → `[value]`.
- [x] Default messages are short English text, the same as Hibernate Validator's defaults where
      possible ("must not be blank").
- [x] Customisation goes through the decorators from topic 01 (1.4):
      `notBlank().withMessage("Name is required")` and `min(18).withCode("age.min")`.
      No extra overloads with message parameters.

### 3.4 Generic types

- [x] Use `Comparable` for numbers and dates: `<C extends Comparable<? super C>> Validator<C>
      min(C value)` works for `Integer`, `Long`, `BigDecimal`, `LocalDate`, ...
- [x] Known pitfall: `min(18)` is a `Validator<Integer>` and won't compile for a `Long` field.
      Decide whether that's acceptable (users write `min(18L)`, documented) or whether number rules
      should take `Number` and compare via `BigDecimal`. Recommendation: `Comparable`, documented.
      It's simpler and type-safe.
- [x] Use `CharSequence` for string rules, so they also work for `String` and `StringBuilder`.

## Tasks: rule set (MVP)

Each rule needs: an implementation, Javadoc (code, args, null behaviour, example), and tests for
null, valid, invalid and boundary values.

### 3.5 General

- [x] `notNull()` (code `NotNull`)
- [x] `check(Predicate<T> test, String code, String message, Object... args)`: one-line custom
      rules. **This is the most important method in this file**: it's what users reach for first.
- [x] `oneOf(T... allowed)` / `oneOf(Collection<T>)` (code `OneOf`, args `[allowed]`)

### 3.6 Strings (`CharSequence`)

- [x] `notBlank()` (code `NotBlank`)
- [x] `notEmpty()` for strings (code `NotEmpty`)
- [x] `length(min, max)`, `minLength(min)`, `maxLength(max)` (code `Size`, args `[min, max]`)
- [x] `matches(String regex)` / `matches(Pattern)`, compiled once when the rule is created (code
      `Pattern`, args `[regex]`)
- [x] `email()`: a deliberately simple check. Document what it accepts and doesn't, and avoid
      regexes that are vulnerable to ReDoS.

### 3.7 Numbers and other `Comparable`s

- [x] `min(value)`, `max(value)`, `between(min, max)` (inclusive; codes `Min`, `Max`, `Range`)
- [x] `positive()`, `positiveOrZero()`, `negative()` for `Number` (codes as in Bean Validation)

### 3.8 Collections and maps

- [ ] **Changed:** Java can't overload no-argument methods by return type, so there is one runtime-dispatched `notEmpty()` for strings, collections, maps and arrays, like `@NotEmpty`. `notEmpty()` overloads for `Collection` and `Map`. Check that overload resolution works with
      lambdas and method references; if it doesn't, use distinct names.
- [ ] **Not done:** left out to keep the set small; `notEmpty()` and `check(...)` cover the common cases. `size(min, max)` for `Collection` (code `Size`)

### 3.9 Dates and times

- [x] `past()`, `pastOrPresent()`, `future()`, `futureOrPresent()` for `LocalDate`,
      `LocalDateTime`, `Instant`, `ZonedDateTime`, `OffsetDateTime` (or `Temporal` plus
      conversion; decide which)
- [x] Overloads taking a `Clock`, so that rules can be tested deterministically. The default uses
      `Clock.systemDefaultZone()` and reads it at validation time, not when the rule is created.
- [ ] **Not done (optional):** age is a business rule; the README keeps `LEGAL_AGE` as the custom-rule example. `olderThan(Period)` / `minAge(int years)` (optional; the README's `LEGAL_AGE` example
      suggests users want it)

## Tasks: quality

- [x] One test class per rule group; a parameterised test for the null policy across all rules.
- [x] A test that every code matches the documented list (no typos like `NotBlank` vs `Notblank`).
- [x] Spring integration test: a Vluent `notBlank()` error and a `@NotBlank` error resolve the same
      `messages.properties` key.
- [x] Keep the rule instances immutable and thread-safe; parameterless rules can be singletons.

## Tasks: docs

- [x] A README table: rule → code → args → default message.
- [x] Replace the hand-written `NOT_BLANK` / `REQUIRED` in the README and `example/` with built-in
      rules.
- [x] State clearly what is **not** included and why (credit cards, URLs, ...): use `check(...)` or a
      custom `Validator`.

## Done when

- A typical DTO can be validated without writing any custom validator for simple fields.
- Every rule has a documented code, args and null behaviour, and they match Bean Validation
  conventions.
- No new dependencies.
