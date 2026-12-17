    # 05 — A complete Spring Boot example, with storage

**Status:** implemented. See "Deviations" for what differs from the plan.

## Deviations

- **Condition:** "self-employed and applying alone" (no co-applicants) instead of "not an existing
  customer". A client could simply claim to be an existing customer.
- **Extra:** a nested `when` block: large loans of self-employed applicants need a detailed purpose.
- **Library fix:** the example showed that `notBlank()` and `notEmpty()` accepted `null`, unlike
  `@NotBlank` and `@NotEmpty`. They now reject it.
- **Error handler:** one `ConstraintViolationException` handler is enough; Spring also matches it as
  the cause of a `TransactionSystemException`.

## Goal

One runnable application that shows every Vluent feature from the README in a realistic place,
including validation when data is stored (Spring Data JPA, Hibernate, in-memory H2).

A reader should learn *where* each kind of rule belongs, not only that the feature exists.

## Where we are

- `POST /users`: `UserValidator` is a bean, applied by the starter. Uses `UserService`.
- `POST /users/{id}/address`: `@ValidateBeanWith(AddressValidator.class)` on the request DTO.
- Data is kept in `ConcurrentHashMap`s. Nothing is validated when it is stored.
- Not shown: lists, nested objects, cross-field rules, most built-in rules, composition, translated
  messages, unit tests of rules.
- `example/README.md` is out of date: it describes `ValidationErrorHandler` and manual
  `VluentSpringValidator` wiring, which are gone.

## Idea: keep users and addresses, add loan applications

The main README opens with a loan application, and that domain needs conditions, lists and
cross-field rules naturally.

| Endpoint                                | Purpose                                                      |
|-----------------------------------------|--------------------------------------------------------------|
| `POST /users`, `GET /users`             | create and list users (now with an email)                    |
| `POST /users/{id}/address`              | set the address of a user                                    |
| `POST /users/{id}/loan-applications`    | submit an application: the rich request validation           |
| `GET /loan-applications/{id}`           | read it back from the database                               |
| `POST /loan-applications/{id}/approval` | approve an amount: **validated only when the entity is stored** |

## Two layers, two jobs

| Layer   | Question                                    | How                                         | May use beans?     |
|---------|---------------------------------------------|---------------------------------------------|--------------------|
| Request | Can we accept this input?                   | `Validator<T>` bean + `@Valid`              | yes (repositories) |
| Entity  | Is this state ever allowed in the database? | `@ValidateBeanWith` on the `@Entity`        | no, pure rules only |

The approval endpoint makes the second layer visible. The service loads a stored application and
changes it; there is no rule on the request. When Hibernate flushes, the entity rule "the approved
amount must not exceed the requested amount" rejects it. This protects every write path, not only
controllers.

Requests and entities are separate classes. They share field-level rules (e.g. `GERMAN_ZIP_CODE`)
as constants.

## Findings from a trial project (Boot 4.1.2, Hibernate, H2)

| Case                                                    | Result                                                                                      |
|---------------------------------------------------------|---------------------------------------------------------------------------------------------|
| Entity with `@ValidateBeanWith`, validator without dependencies | Works with no configuration, on insert and on update                                |
| Validator with a bean in its constructor                | **Fails even for valid data**: `Could not find default constructor`                         |
| Same, with Spring's `ValidatorFactory` given to Hibernate | Works                                                                                     |
| Exception when validation runs at commit                | `TransactionSystemException` → `RollbackException` → `ConstraintViolationException`         |
| Exception with an explicit `flush()`                    | `ConstraintViolationException` directly                                                     |

Reason for the second row: Hibernate builds its own `ValidatorFactory` and does not use Spring's, so
the starter cannot supply the instances.

**Consequence:** the main README was wrong where it said that with the starter `@ValidateBeanWith`
validators can use beans "or JPA". See step 1.

Even when wired, an entity rule should not query a repository: it runs inside Hibernate's flush, and
the query could trigger another flush. Uniqueness belongs in the request layer plus a database
constraint.

## Plan

### Step 1: Correct the main README (small, independent)

- [x] State that with JPA, `@ValidateBeanWith` validators need a no-argument constructor by default.
- [x] Say that entity rules should be pure, and why.
- [ ] (not done, as recommended) Optional, separate decision: should the starter pass Spring's `ValidatorFactory` to Hibernate?
      Recommendation: **not now**. `HibernatePropertiesCustomizer` is in different packages in Boot
      3.5 and 4, and it would encourage repository calls during a flush.

### Step 2: Move storage to the database

- [x] Add `spring-boot-starter-data-jpa` and `h2` (runtime). Remove the explicit
      `hibernate-validator` and `jackson-databind` dependencies if the starters already bring them.
- [x] Configure H2 in memory, `ddl-auto=create-drop`, `open-in-view=false`.
- [x] Entities: `UserEntity` (unique email), `AddressEmbeddable`, `LoanApplicationEntity`.
- [x] Repositories: `UserRepository`, `LoanApplicationRepository`. Services become transactional.
- [x] Split DTOs into requests and responses; the client no longer sends an `id`.
- [x] Keep the current endpoints and tests working.

### Step 3: Request validation

- [x] `UserValidator` bean: legal age; email format, then `!users.existsByEmail(...)`.
- [x] `LoanApplicationRequest`: amount, purpose, employment, income, tax ID, desired start and end,
      contact emails (list), tags (set), co-applicants (list of objects with an address).
- [x] `LoanApplicationValidator` bean covering the matrix below.
- [x] A second bean for the same type, `LoanLimitsValidator`, with `@Order` and limits from
      configuration properties.
- [x] Keep `@ValidateBeanWith` on the address request as the Bean Validation example. Do not also
      register a `Validator` bean for it, or its rules run twice.

### Step 4: Validation on save

- [x] `LoanApplicationEntity` with `@ValidateBeanWith(LoanApplicationInvariants.class)`, a
      `DelegatingValidator` with pure rules: approved amount ≤ requested amount; approved amount
      present if the status is `APPROVED`.
- [x] The approval service changes the entity and calls `flush()`, so the violation surfaces inside
      the service as a plain `ConstraintViolationException`.
- [x] `PersistenceErrorHandler` in the example returns the same `errors` format as the starter:
      - `ConstraintViolationException`, also when nested in `TransactionSystemException` → 422
      - `DataIntegrityViolationException` (two requests with the same email at once) → 409
- [x] Show in the example's README that these errors have path and message but **no Vluent code**,
      because a constraint violation cannot carry it.

### Step 5: Messages

- [x] `messages.properties` and `messages_de.properties` with `NotBlank`, `age.min` and others.
- [x] Avoid arguments in messages shared by annotations and Vluent rules (e.g. `Size`): Spring numbers
      the arguments differently for the two.

### Step 6: Tests

- [x] Unit tests of single rules and of `LoanApplicationValidator`, without Spring. This shows the
      main selling point: rules are testable objects.
- [x] HTTP tests: one valid and one invalid case per endpoint; translated messages with
      `Accept-Language: de`.
- [x] Storage tests: saving an invalid entity through the repository fails on insert and on update,
      and the stored row is unchanged.

### Step 7: Documentation

- [x] Rewrite `example/README.md`: how to run it, a table "feature → file", and `curl` examples with
      their real responses.
- [x] Link it from the Spring Boot section of the main README, and mention it in `CHANGELOG.md`.

## Feature matrix

Every row needs a place in the code and a test.

| README feature                              | Where in the example                                                   |
|---------------------------------------------|------------------------------------------------------------------------|
| `field` + built-in rules                    | `LoanApplicationValidator`: `min`, `between`, `oneOf`, `maxLength`, `positive`, `futureOrPresent` |
| `field` with a nested validator             | co-applicant → address: `coApplicants[0].address.zipCode`              |
| `each` on a list and on a set               | contact emails `contactEmails[1]`; tags `tags`                         |
| `when`, combined predicates, nested blocks  | self-employed **and not** with co-applicants → higher income; tax ID    |
| `rule` + `at`                               | desired end must be after the start                                    |
| `and` / `andThen`                           | purpose: not blank and max length / email: not blank, then format      |
| `withCode` / `withMessage` / `invert`       | income rule / custom text / email must not be from a blocked domain    |
| `check`                                     | unique email; tax ID format                                            |
| Validator bean that uses another bean       | `UserValidator` with `UserRepository`                                  |
| Several beans for one type, `@Order`        | `LoanApplicationValidator`, `LoanLimitsValidator`                      |
| Together with `@NotBlank`                   | `CreateUserRequest`                                                    |
| `@ValidateBeanWith` on a request            | address request                                                        |
| `@ValidateBeanWith` **on save**             | `LoanApplicationEntity`                                                |
| Problem details, translated messages        | all endpoints, English and German                                      |
| Date rules with a `Clock`                   | a `Clock` bean passed to the date rules, fixed in tests                |
| Using a validator without Spring            | unit tests                                                             |

Left out on purpose: plain Spring MVC without Boot (`@InitBinder`), because it would compete with the
starter in the same application; and built-in rules that differ only in detail (`negative`,
`pastOrPresent`, ...), which the README table covers.

## Decisions (all confirmed as recommended)

1. **Domain:** add loan applications? Recommendation: yes. Users and addresses alone can't show
   conditions, lists and cross-field rules without feeling forced.
2. **Status for violations on save:** 422, or 400 like request errors? Recommendation: 422, because
   the request was well-formed but the change is not allowed.
3. **Existing API:** may `POST /users` require an `email`? Recommendation: yes; it allows a realistic
   uniqueness rule instead of the current "same first and last name" check.

## Order

Step 1 is independent. Steps 2 → 3 → 4 build on each other; add the tests of step 6 along with each
one. Steps 5 and 7 come last. After steps 2 and 4 the example already answers the storage question.

## Done when

- `./mvnw spring-boot:run` starts with no external services.
- Every row of the feature matrix exists in the code and has a test.
- An invalid entity cannot be stored, also when the controller is bypassed.
- Every `curl` example in `example/README.md` returns what is documented.
