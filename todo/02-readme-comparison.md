# 02 — README: "Why Vluent?" comparison and honest positioning

**Priority:** do this last. The comparison has to describe the library as it is after topics 01,
03 and 04. Tasks 2.1 and 2.2 can start now.

## Status: implemented, except 2.6 (review by outside developers)

- README: new "Why Vluent" section with a comparison table (Vluent, Bean Validation/Hibernate
  Validator, YAVI, Spring `Validator`), "Use it together with Bean Validation", "When not to use
  Vluent", and a "Design notes" section. Javadoc badge added.
- The README examples are tested: `vluent/src/test/.../readme/ReadmeExamplesTest.java` and
  `vluent-spring-boot-starter/src/test/.../ReadmeSpringExamplesTest.java`. The test found a wrong
  sample output in the intro: `[5]` was shown, but the `matches(...)`-based rule reported the regex
  as its argument. `GERMAN_ZIP_CODE` now uses `check(..., 5)`.
- `scripts/release.sh` updates the README version numbers and notes that `verify` runs the README
  tests.

## Research notes (checked 2026-12-15)

Refresh these when the comparison table is updated.

**Hibernate Validator** (reference implementation of Jakarta Validation)
- 9.0.0.Final released May 2025; 9.0 and 9.1 implement Jakarta Validation 3.1 and require Java 17.
  Sources: https://hibernate.org/validator/releases/9.0/,
  https://in.relation.to/2025/05/20/hibernate-validator-9-0-0-Final/,
  https://docs.hibernate.org/validator/9.1/whats-new/en-US/html_single
- Annotation- and reflection-based; conditional rules through groups / group sequence providers or
  custom class-level constraints; violations carry a message template, path and constraint
  attributes. Spring derives codes such as `NotBlank.user.name` and arguments from them.

**YAVI** — https://github.com/making/yavi, https://yavi.ik.am/0.18/en/index.html
- 0.18.3; Java 21+ for 0.18, Java 8+ for 0.17 and earlier (README).
- "No reflection", "No runtime annotations", no required runtime dependency (README).
- Classic API: `ValidatorBuilder.<User>of()._string(User::name, "name", c -> c.notNull()...)`;
  0.18 recommends a schema-first API (`Yavi.schema()`).
- Conditions: `constraintOnCondition((user, context) -> ..., b -> ...)`, with a
  `ConstraintContext`; groups: `constraintOnGroup` (using-yavi.html).
- Cross-field: `constraintOnTarget(predicate, name, messageKey, message)` (cross-field-rules.html).
- Nested/collections: `nest`, `nestIfPresent`, `forEach`; paths like `histories[0].revision`
  (objects-and-collections.html).
- `ConstraintViolation`: `name()`, `messageKey()`, `message()`, `args()`, `params()`,
  `violatedValue()`; `details()` without the value (violations.html).
- Spring: functional adapters, `violations.apply(result::rejectValue)`, `BiConsumerFactory<Errors>`,
  `MessageSourceMessageFormatter`. No Spring Boot starter and no `Validator` bean auto-wiring found
  (integrations-spring.html).
- Running together with `@NotBlank` in one validation: not documented in the pages read.
- Built-in constraints: an extensive set (strings ~35, numbers, temporal, collections, maps;
  `uuid`, `ip`, `url`, `luhn`, `password`, ...) (built-in-constraints.html).

**Spring `Validator`** — https://docs.spring.io/spring-framework/reference/core/validation/validator.html
- `supports(Class)`, `validate(Object, Errors)`; `ValidationUtils.rejectIfEmpty`,
  `errors.rejectValue(field, code)`; nested validators with `pushNestedPath` /
  `ValidationUtils.invokeValidator` / `popNestedPath`; `validateObject(Object)` since 6.1.

**java-fluent-validator** (`br.com.fluentvalidator`) — https://github.com/mvallim/java-fluent-validator
- `AbstractValidator<T>`, `rules()`, `ruleFor(Getter).must(...).when(...).withMessage(...)
  .withFieldName(...)`, `whenever(...).withValidator(...)`, `ruleForEach(...)`.
- Errors have `field`, `attemptedValue`, `message`, `code`. No runtime dependencies (all test
  scope in the pom). Spring usage shown with `@Component` validators; no Spring Boot integration.
- README: JDK 8–17. Maven Central shows 1.10.0 as the latest release; master is 1.10.1-SNAPSHOT.

## Problem

The first question an experienced developer asks is: *"Why not Bean Validation, YAVI or a Spring
`Validator`?"* The README doesn't answer it. It also makes claims that aren't fully true yet:

- *"`ProblemDetail` responses just work"*: the user has to write their own
  `@RestControllerAdvice` (see the example app).
- *"Fits Spring Boot"*: only with manual `@InitBinder` wiring per controller.

Developers trust a library more when its README is honest about its limits than when it oversells.

## Goal

A reader decides within one minute whether Vluent fits their problem. Every claim in the README is
true, and every code snippet compiles.

## Tasks

### 2.1 Research the alternatives (facts, not impressions)

For each library, write down facts with a link to the source:

- [x] **Jakarta Bean Validation / Hibernate Validator:** annotations, conditional rules (groups,
      `@ScriptAssert`, custom class-level constraints), error model (`ConstraintViolation`: no
      separate code/args), reflection, dependencies.
- [x] **YAVI:** the closest competitor (typed, fluent, getter-based). Compare its API, built-in
      constraints, conditional rules (`constraintOnCondition`), error model, Spring support and
      size.
- [x] **Spring `Validator` + `ValidationUtils`:** imperative, Spring-only, `Errors` API.
- [x] **Researched, not in the table:** see the research notes; kept out to keep the table to four columns. Optionally: `br.com.fluentvalidator` (Java port of .NET FluentValidation) and Apache Commons
      Validator.
- [x] Record the versions checked and the date, so the table can be refreshed later.

### 2.2 Define the comparison dimensions

Recommended columns: style (annotations / fluent / imperative), conditional rules, cross-field
rules, rule reuse and testability, error codes + args (i18n), nested/collection paths, reflection
needed, required dependencies, Spring MVC integration, Bean Validation interop, minimum Java version.

- [x] Keep it to 8–10 rows; a long table won't be read.
- [x] Use plain ✔ / ✖ / "partial" with a footnote, not marketing words.

### 2.3 Write the "Why Vluent?" section

- [x] One paragraph on the problem: business rules with conditions don't fit annotations, and
      hand-written `if`/`else` blocks can't be tested or reused.
- [x] The comparison table from 2.2.
- [x] **"Use it together with Bean Validation"**: make clear that Vluent complements `@NotBlank` and
      doesn't replace it. This is the main positioning and differs from YAVI, which replaces it.
- [x] **"When not to use Vluent"**: e.g. simple DTOs that annotations already cover; teams
      standardised on YAVI; Java < 21 (unless the minimum version is lowered later).

### 2.4 Fix the README claims and structure

- [x] Remove or reword claims that topic 04 hasn't made true yet ("`ProblemDetail` just works").
- [x] New order: one-line pitch → 15-line example (typed validator, topic 01) → error output →
      "Why Vluent?" → installation → guide (rules, composition, conditions, collections, cross-field)
      → Spring → Bean Validation → design notes → license.
- [x] Add a **"Design notes"** section with the decisions from topic 01 (1.5): null handling,
      exceptions are not swallowed, validators are immutable and thread-safe, no reflection.
- [x] Add a built-in rules table with codes and args (from topic 03).
- [x] Add a javadoc.io badge and link.

### 2.5 Keep README snippets compiling

- [x] Add `ReadmeExamplesTest` in `src/test` that contains every README snippet in compilable form
      and checks the documented output (paths, codes, args).
- [x] Add a checklist item to the release process (`scripts/release.sh` or a release checklist):
      "README examples test passes and the version numbers are updated".

### 2.6 Review

- [ ] **Open:** needs people who don't know the project. Ask one or two Java developers who don't know the project to read only the README and answer:
      "What does it do? Would you use it? What's unclear?" Fix what they stumble on.

## Done when

- The README answers "why not X?" with facts, and names the cases where Vluent is the wrong choice.
- No claim in the README is false for the released version.
- All snippets are covered by a test.
