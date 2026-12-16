# Vluent Spring Boot example

A small loan application API that shows the features of [Vluent](../README.md) in a Spring Boot
application with Spring Data JPA, Hibernate and an in-memory H2 database.

## Where rules live

| Layer   | Question                                    | How                                                                     | Can use beans?    |
|---------|---------------------------------------------|-------------------------------------------------------------------------|-------------------|
| Request | Can we accept this input?                   | a `Validator<T>` bean and `@Valid`, or `@ValidateBeanWith` on the DTO   | yes               |
| Entity  | Is this state ever allowed in the database? | `@ValidateBeanWith` on the `@Entity`; Hibernate runs it on insert and update | no, pure rules only |

| Endpoint                                | Validated by                                                                |
|-----------------------------------------|-----------------------------------------------------------------------------|
| `POST /users`                           | `UserValidator` and annotations                                             |
| `GET /users`                            | –                                                                           |
| `POST /users/{id}/address`              | `AddressValidator`, through `@ValidateBeanWith`, and annotations            |
| `POST /users/{id}/loan-applications`    | `LoanApplicationValidator`, then `LoanLimitsValidator`                      |
| `GET /loan-applications/{id}`           | –                                                                           |
| `POST /loan-applications/{id}/approval` | `LoanApplicationInvariants`, **only when the entity is saved**              |

## Run

The example uses the current snapshot of Vluent. From the repository root:

```bash
./mvnw install
cd example
./mvnw spring-boot:run
```

The application listens on `http://localhost:8080`. The data is gone when it stops.

## Try it

### 1. Create a user

```bash
curl -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"Ada","lastName":"Lovelace","birthDate":"1990-12-10","email":"ada@example.com"}'
```

→ **201**. Keep the `id` of the response for the next steps:

```bash
USER_ID=...
```

Now a request with three mistakes. The errors of `@NotBlank` and of the `UserValidator` bean,
which asks the database whether the email is taken, arrive together:

```bash
curl -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"","lastName":"Lovelace","birthDate":"2020-01-01","email":"ada@example.com"}'
```

→ **400**

```json
"errors": [
  { "field": "firstName", "code": "NotBlank",    "message": "must not be blank" },
  { "field": "birthDate", "code": "age.min",     "message": "must be at least 18 years old" },
  { "field": "email",     "code": "email.taken", "message": "is already registered" }
]
```

The same request in German. The texts are in `messages_de.properties`, by error code:

```bash
curl -X POST localhost:8080/users -H 'Content-Type: application/json' -H 'Accept-Language: de' \
  -d '{"firstName":"","lastName":"Lovelace","birthDate":"2020-01-01","email":"ada@example.com"}'
```

→ **400**

```json
"errors": [
  { "field": "firstName", "code": "NotBlank",    "message": "darf nicht leer sein" },
  { "field": "birthDate", "code": "age.min",     "message": "Mindestalter: 18 Jahre" },
  { "field": "email",     "code": "email.taken", "message": "ist bereits registriert" }
]
```

### 2. Set the address

```bash
curl -X POST localhost:8080/users/$USER_ID/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"","zip_code":"123","country":"DE"}'
```

→ **400**. The five-digit rule applies only if the country is `DE`.

```json
"errors": [
  { "field": "city",    "code": "NotBlank",         "message": "must not be blank" },
  { "field": "zipCode", "code": "ValidateBeanWith", "message": "German zip code must have 5 digits" }
]
```

With `@ValidateBeanWith`, the code is always `ValidateBeanWith`: a Bean Validation error cannot carry
the code of the Vluent rule. So these messages can't be translated by code either. Use a validator
bean if you need the codes.

### 3. Apply for a loan

```bash
curl -X POST localhost:8080/users/$USER_ID/loan-applications -H 'Content-Type: application/json' \
  -d '{"amount":500,"purpose":"Machines","employment":"SELF_EMPLOYED","income":30000,
       "desiredStart":"2099-07-01","desiredEnd":"2099-01-01",
       "contactEmails":["ada@example.com","nope"]}'
```

→ **400**: a cross-field rule, a list element, two conditional rules, and the limit from
`application.properties`

```json
"errors": [
  { "field": "desiredEnd",       "code": "date.order",          "message": "must be after the start date" },
  { "field": "contactEmails[1]", "code": "Email",               "message": "must be a well-formed email address" },
  { "field": "income",           "code": "income.selfEmployed", "message": "must be at least 40,000 if you are self-employed and apply alone" },
  { "field": "taxId",            "code": "NotBlank",            "message": "must not be blank" },
  { "field": "amount",           "code": "loan.limit",          "message": "must be between 1,000 and 100,000" }
]
```

Nested objects report the full path:

```bash
curl -X POST localhost:8080/users/$USER_ID/loan-applications -H 'Content-Type: application/json' \
  -d '{"amount":20000,"purpose":"New kitchen","employment":"EMPLOYED","income":35000,
       "desiredStart":"2099-01-01","desiredEnd":"2101-01-01","contactEmails":["ada@example.com"],
       "coApplicants":[{"name":"Grace","address":
         {"street":"Main 1","city":"Berlin","zip_code":"123","country":"DE"}}]}'
```

→ **400**

```json
"errors": [
  { "field": "coApplicants[0].address.zipCode", "code": "zip.de", "message": "German zip code must have 5 digits" }
]
```

A valid application:

```bash
curl -X POST localhost:8080/users/$USER_ID/loan-applications -H 'Content-Type: application/json' \
  -d '{"amount":20000,"purpose":"New kitchen","employment":"EMPLOYED","income":35000,
       "desiredStart":"2099-01-01","desiredEnd":"2101-01-01","contactEmails":["ada@example.com"]}'
```

→ **201**. Again, keep the `id`:

```bash
LOAN_ID=...
```

### 4. Approve it: validation when storing

The request has no rules. The service changes the stored entity, and Hibernate refuses to write it:

```bash
curl -X POST localhost:8080/loan-applications/$LOAN_ID/approval -H 'Content-Type: application/json' \
  -d '{"approvedAmount":25000}'
```

→ **422**, and the stored application is unchanged

```json
"errors": [
  { "field": "approvedAmount", "code": "ValidateBeanWith", "message": "must not exceed the requested amount" }
]
```

```bash
curl -X POST localhost:8080/loan-applications/$LOAN_ID/approval -H 'Content-Type: application/json' \
  -d '{"approvedAmount":15000}'
```

→ **200**, with `"status":"APPROVED"`

## Good to know when validating entities

- **No Spring beans in the validator.** Hibernate creates it with its no-argument constructor, not
  through Spring. A validator that takes a bean makes every save fail, even with valid data.
- **No queries in the rules.** They run while Hibernate flushes. Check things like uniqueness in the
  request validator, and back them with a database constraint: two requests can pass the validator at
  the same time. `PersistenceErrorHandler` answers the loser with **409**.
- **The exception depends on when Hibernate writes.** With `saveAndFlush` it is a
  `ConstraintViolationException`; at commit, the same exception is wrapped in a
  `TransactionSystemException`. `PersistenceErrorHandler` handles both.

## Feature → file

Main code is in `src/main/java/rocks/drnd/vluent_example`, tests are in `src/test/java`.

| Feature                                              | Where                                                           |
|------------------------------------------------------|-----------------------------------------------------------------|
| `field` with built-in rules                          | `LoanApplicationValidator`                                      |
| Nested validator, list of objects                    | `LoanApplicationValidator`: `CO_APPLICANT`, `COMPLETE_ADDRESS`  |
| `each` on a list and on a set                        | `LoanApplicationValidator`: `contactEmails`, `tags`             |
| `when`, combined conditions, nested blocks           | `LoanApplicationValidator`                                      |
| Cross-field rule with `rule` and `at`                | `LoanApplicationValidator`: `END_AFTER_START`                   |
| `and`, `andThen`, shared rules                       | `CommonRules`                                                   |
| `withCode`, `withMessage`, `invert`                  | `UserValidator`: `NOT_DISPOSABLE`                               |
| Own rules: `check`, lambda                           | `CommonRules`: `TAX_ID`; `UserValidator`: `legalAge`            |
| Validator bean that uses a repository                | `UserValidator`                                                 |
| Several validator beans for one type, with `@Order`  | `LoanApplicationValidator`, `LoanLimitsValidator`               |
| `@ValidateBeanWith` on a request                     | `Address`, `AddressValidator`                                   |
| `@ValidateBeanWith` on an entity                     | `LoanApplicationEntity`, `LoanApplicationInvariants`            |
| Errors while saving as problem details               | `PersistenceErrorHandler`                                       |
| Translated messages                                  | `messages.properties`, `messages_de.properties`                 |
| Date rules with a `Clock`                            | `ClockConfig`, `FixedClockConfig` (test)                        |
| Testing rules without Spring                         | `LoanApplicationValidatorTest`, `UserValidatorTest`             |
| Testing that invalid entities can't be stored        | `LoanApplicationStorageTest`                                    |
