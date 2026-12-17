# Changelog

## Unreleased (0.0.6)

### Added

- `Vluent.validator(Class)` and `ValidatorBuilder`: build a reusable, immutable, thread-safe
  `Validator<T>` once per type with `field`, `each`, `rule` and `when` (a `Predicate` condition
  with a block of rules).
- `Validator.and`, `Validator.andThen`, `Validator.withCode` and `Validator.withMessage` for
  combining rules and customising their errors.
- `DelegatingValidator`: exposes a built validator as a class, e.g. for `@ValidateBeanWith`.
- `Rules`: built-in rules `notNull`, `notBlank`, `notEmpty`, `length`, `minLength`, `maxLength`,
  `matches`, `email`, `oneOf`, `min`, `max`, `between`, `positive`, `positiveOrZero`,
  `negative`, `negativeOrZero`, `past`, `pastOrPresent`, `future`, `futureOrPresent`, and
  `check(predicate, code, message, args...)` for one-line custom rules. `null` is valid for all
  rules except `notNull`, `notBlank` and `notEmpty`; error codes are the Bean Validation constraint names.
- `vluent-spring-boot-starter`, a new artifact, tested with Spring Boot 3.5 and 4.1:
  - every `Validator<T>` bean runs for `@Valid` arguments of type `T` in Spring MVC, next to Bean
    Validation, with no `@InitBinder` (`vluent.web.enabled`, default `true`);
  - validators named in `@ValidateBeanWith` can be Spring beans or take beans in their
    constructor;
  - optional RFC 9457 problem details for validation errors, with messages resolved through the
    `MessageSource` (`vluent.web.problem-details.enabled`, default `false`).
- `io.github.drndivoje.vluent.spi`: `ValidatorInstanceFactory` and `ValidatorInstanceFactoryAware`,
  a small service provider interface that lets framework integrations create the validators of
  `@ValidateBeanWith`.

### Changed

- The example application stores its data with Spring Data JPA in an in-memory database, and shows
  all features, including validation of entities when they are saved.
- The build is now a multi-module Maven project: `vluent-parent`, `vluent` (the core, still without
  required dependencies) and `vluent-spring-boot-starter`. The `vluent` coordinates are unchanged.
- `Validator.and`, `andThen`, `withCode`, `withMessage` and `invert` infer the validated type from
  their context, e.g. `Validator<String> NAME = notBlank().withMessage("...")` and
  `notNull().andThen(past())`.
- Exceptions thrown by validators are no longer converted into validation
  errors. They propagate to the caller. A validator returning `null` causes a
  `NullPointerException`.
- `Validator.invert()` no longer includes the value in its message
  (`"Inverted validation failed"`).

### Removed (breaking)

- `Vluent.createValidation()`, `Vluent.ChainedValidator` and `Vluent.PreconditionValidation`:
  use `Vluent.validator(Class)`.
- `Precondition`: use `java.util.function.Predicate` with `ValidatorBuilder.when`.
- `Vluent.scan(Object)` and `@ValidateWith`: use `Vluent.validator(Class)`.

| Before                                          | After                                                        |
|-------------------------------------------------|--------------------------------------------------------------|
| `.on("name", user.name(), NOT_BLANK)`           | `.field("name", User::name, NOT_BLANK)`                      |
| `.onEach("emails", user.emails(), EMAIL)`       | `.each("emails", User::emails, EMAIL)`                       |
| `.on(user, RULE)`                               | `.rule(RULE)`                                                |
| `.when(precondition).then("x", user.x(), RULE)` | `.when(predicate, rules -> rules.field("x", User::x, RULE))` |
| `.validate()`                                   | `.build()` once, then `validator.validate(user)`             |
