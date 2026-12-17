# 04 — Zero-setup Spring Boot integration

**Priority:** third. It works with today's `Validator<T>`, but is far more useful with topic 01 (typed
validators as beans).

## Status: implemented (0.0.6, unreleased)

Decisions taken during implementation:

- **Modules:** `vluent-parent` (root `pom.xml`), `vluent` (core, moved to `vluent/` with
  `git mv`), `vluent-spring-boot-starter`. `VluentSpringValidator` stays in core. `example/`
  stays a separate build and is the end-to-end test (real HTTP, Boot 4.1).
- **Versions:** the starter is compiled against the oldest supported Boot, 3.5.16
  (`spring-boot.version` in the parent POM). CI runs the starter tests with 3.5.16 and 4.1.2.
  The tests avoid Boot APIs that moved between 3 and 4 (`@WebMvcTest`, `WebMvcAutoConfiguration`):
  they use `WebApplicationContextRunner` with `@EnableWebMvc` and `MockMvcBuilders`.
- **Attaching validators:** an `@InitBinder` `@ControllerAdvice`. It uses
  `binder.getTargetType()` when `binder.getTarget()` is `null`. Records bound from form data use
  constructor binding, and the target doesn't exist yet when `@InitBinder` runs.
- **Type resolution:** from the merged bean definition (`@Bean` method return type or bean
  class), falling back to the instance class. If neither resolves, the application fails at
  startup with a message that shows the fix.
- **`@ValidateBeanWith` SPI:** `io.github.drndivoje.vluent.spi.ValidatorInstanceFactory` and
  `ValidatorInstanceFactoryAware` in core (Spring-free, exported). The starter registers a
  `BeanPostProcessor` that hands a Spring-backed factory to the constraint validator, which Spring
  creates as a bean through `SpringConstraintValidatorFactory`. No `ServiceLoader` and no static
  state. The factory uses the unique bean of the validator class if there is one, otherwise
  `AutowireCapableBeanFactory#createBean` (constructor injection).
- **Double execution:** detected at startup and logged as a warning; not prevented.
- **Problem details:** `VluentProblemDetailsHandler` handles only `MethodArgumentNotValidException`,
  is off by default, is `@ConditionalOnMissingBean`, and has `@Order(-1)` so that, once enabled,
  it wins over a generic `ResponseEntityExceptionHandler`. Errors on the object itself have an
  empty `field`.
- **Not done:** WebFlux, `HandlerMethodValidationException` (method validation), configurable
  response format.

## Problem

Spring support exists, but it takes manual wiring:

- Every controller needs an `@InitBinder` method that creates a `VluentSpringValidator`. Forget it
  once, and that validation silently doesn't run.
- Users write their own `@RestControllerAdvice` to turn errors into a response, as the example app
  does.
- With `@ValidateBeanWith`, Vluent validators are created through reflection with a no-argument
  constructor. They **can't use Spring beans**, e.g. a repository for "email must be unique",
  which is one of the most common business rules.

## Goal

Add the starter dependency, declare a `Validator<User>` bean, and `@Valid User` is validated by
Vluent next to the Bean Validation annotations. Errors come out as field errors, and optionally as
a `ProblemDetail` response. The core artifact stays dependency-free.

```java
@Configuration
class ValidationConfig {
  @Bean
  Validator<User> userValidator(UserRepository users) {
    return Vluent.validator(User.class)
        .field("email", User::email, notBlank().andThen(email()))
        .field("email", User::email, check(e -> !users.existsByEmail(e), "email.taken", "already registered"))
        .build();
  }
}

@PostMapping("/users")
User create(@RequestBody @Valid User user) { ... }   // no @InitBinder needed
```

## Design decisions (take these first)

### 4.1 Module layout (this is what keeps the core zero-dependency)

- [x] Convert the build to a multi-module Maven project:
      - `vluent` (core, no dependencies; Spring and Jakarta stay optional/provided as today)
      - `vluent-spring-boot-starter` (auto-configuration, depends on `vluent` and
        `spring-boot-autoconfigure`)
- [x] Decide whether `VluentSpringValidator` stays in core (optional Spring dependency, usable in
      non-Boot Spring MVC) or moves to a `vluent-spring` module. Recommendation: keep it in core,
      because moving it breaks existing users and the optional dependency costs nothing.
- [x] Decide the supported versions: Spring Boot 3.x (Spring 6) and/or 4.x (the example uses
      4.1.2). Recommendation: support both if the auto-configuration API allows it, and test both in
      CI.
- [x] **Decided: stays separate**, built by CI after `install`. Decide whether `example/` becomes a module of the build (it then always compiles against the
      current code) or stays separate.

### 4.2 How validators are attached

- [x] Use a `@ControllerAdvice` with an `@InitBinder` method registered by the auto-configuration.
      For each binder, check the target type and add the matching Vluent validators.
      **Do not** replace the global MVC validator (`WebMvcConfigurer.getValidator`): that would
      disable Bean Validation.
- [x] Opt-in vs automatic: recommendation is **automatic for every `Validator<T>` bean**, with
      `vluent.web.enabled=false` to switch it off.

## Tasks

### 4.3 Build restructuring

- [x] Add a parent POM with shared plugin configuration (compiler, Spotless, Javadoc, sources,
      signing, Central publishing). Pin the surefire version (it currently falls back to 2.12.4).
- [x] Move the current sources into the `vluent` module without changing them.
- [x] Update `scripts/release.sh` and the GitHub Actions workflow to build and publish both
      artifacts with the same version.

### 4.4 Finding the validators

- [x] Collect all beans of type `io.github.drndivoje.vluent.api.Validator`.
- [x] Resolve each bean's `T` with `ResolvableType` (from the bean definition, so that `@Bean`
      methods returning `Validator<User>` work, and from the class for `implements Validator<User>`).
- [x] If `T` can't be resolved (e.g. a lambda bean declared as a raw `Validator`), **fail at startup**
      with a clear message that shows how to fix it. Don't skip it silently.
- [x] Several validators for the same type: all of them run, in `@Order` / `Ordered` order.
- [x] Subtypes: a `Validator<Person>` also applies to `Employee extends Person`. Decide and test this.

### 4.5 Registering for web requests

- [x] Spring MVC: an `@InitBinder` advice that calls `binder.addValidators(...)` with a
      `VluentSpringValidator` for each matching validator.
- [ ] **Not done (second step):** Spring WebFlux: the same, behind `@ConditionalOnWebApplication(type = REACTIVE)`. It can come
      in a second step.
- [x] Out of scope for v1, but write it down: method validation (`@Validated` on services) and
      `@Valid` on nested objects. Document what is and isn't covered.

### 4.6 Spring beans inside `@ValidateBeanWith`

- [x] Add a small SPI in core so that `VluentJakartaBeanValidator` asks a factory for validator
      instances instead of calling the no-argument constructor directly, e.g. an interface
      `ValidatorInstanceFactory`. The default implementation is today's reflection code.
- [x] Keep the SPI free of Spring types. The starter provides an implementation that takes the
      validator from the `ApplicationContext` (if it's a bean) or creates it with
      `AutowireCapableBeanFactory.createBean` (so constructor injection works).
- [x] Decide how the starter installs the factory: `ServiceLoader`, or constructor injection
      through Spring's `SpringConstraintValidatorFactory` (which already creates
      `ConstraintValidator`s as beans). Spike both and pick the one that doesn't need global static
      state.
- [x] Prevent double execution: if a class has `@ValidateBeanWith(UserValidator.class)` **and** a
      `Validator<User>` bean is registered, the same rules would run twice. Detect this at startup
      and log a warning, or document it clearly.

### 4.7 Error responses (optional feature)

- [x] **Partly done:** only `MethodArgumentNotValidException`; `HandlerMethodValidationException` is not handled yet. Add a `ProblemDetail` (RFC 9457) handler for `MethodArgumentNotValidException` and
      `HandlerMethodValidationException`, in the format the README already shows
      (`errors: [{field, code, message}]`).
- [x] **Off by default** (`vluent.web.problem-details.enabled=true` to switch it on) and
      `@ConditionalOnMissingBean`: a library must not take over an application's own error
      handling.
- [x] Resolve messages through the application's `MessageSource` (codes → `messages.properties`,
      args filled in, `Locale` from the request), falling back to the default message.
- [ ] **Not done, on purpose:** wait until users ask. Make the field names and the extra properties configurable only if users ask for it. Start
      with one fixed format.

### 4.8 Configuration properties

- [x] `vluent.web.enabled` (default `true`)
- [x] `vluent.web.problem-details.enabled` (default `false`)
- [x] **Changed:** the metadata is written by hand in `META-INF/spring-configuration-metadata.json` (two properties), so no annotation processor is needed. Add the `spring-boot-configuration-processor` metadata so the IDE autocompletes the
      properties.

### 4.9 Tests

- [x] Auto-configuration tests with `ApplicationContextRunner`: with and without web, properties
      on/off, user-defined beans take precedence, startup failure for unresolvable `T`.
- [x] `@WebMvcTest` end to end: Vluent and `@NotBlank` errors in one response, with correct field
      paths for nested and list properties.
- [x] A `@ValidateBeanWith` validator with an injected bean.
- [x] A CI matrix for the supported Spring Boot versions.

### 4.10 Docs and example

- [x] README "Spring Boot" section: add the starter → declare the bean → done. Then the properties
      table, then "manual setup without Boot" (today's `@InitBinder` way).
- [x] Remove `@InitBinder` and the hand-written `ValidationErrorHandler` from `example/`, and
      show the "email must be unique" rule with an injected repository.

## Done when

- A Spring Boot app needs only the starter dependency and a `Validator<T>` bean for `@Valid` to run
  Vluent rules, next to Bean Validation.
- Validators can use Spring beans, both as beans and through `@ValidateBeanWith`.
- The core `vluent` artifact still has zero required dependencies.
- Both supported Spring Boot versions are tested in CI.
