# Vluent Spring Boot example

A Spring Boot application that shows the two ways to use [Vluent](../README.md) with `@Valid`:

| Endpoint                     | Integration                   | Rules                                                              |
|------------------------------|-------------------------------|--------------------------------------------------------------------|
| `POST /users`                | `VluentSpringValidator`       | `UserValidator`: birth date required, user must be at least 18     |
| `POST /users/{id}/address`   | `@ValidateBeanWith` (JSR 303) | `AddressValidator`: zip code required; 5 digits if country is `DE` |
| `GET /users`                 | –                             | –                                                                  |

Vluent errors are returned together with standard annotation errors (`@NotBlank`) as RFC 9457
problem details, by `ValidationErrorHandler`. Data is kept in memory.

## Run

The example uses the current snapshot of Vluent. From the repository root:

```bash
./mvnw install
cd example
./mvnw spring-boot:run
```

The application listens on `http://localhost:8080`.

## Try it

### Users

Valid user → **201**. The response contains the user's `id`.

```bash
curl -i -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"Max","lastName":"Musterman","birthDate":"1990-01-01"}'
```

Younger than 18 → **400**

```bash
curl -i -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"Kid","lastName":"Musterman","birthDate":"2020-01-01"}'
```

```json
"errors": [
  { "field": "birthDate", "code": "age.min", "message": "must be at least 18 years old" }
]
```

Blank first name and younger than 18 → **400** with a Vluent error and a `@NotBlank` error

```bash
curl -i -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"","lastName":"Musterman","birthDate":"2020-01-01"}'
```

```json
"errors": [
  { "field": "birthDate", "code": "age.min",  "message": "must be at least 18 years old" },
  { "field": "firstName", "code": "NotBlank", "message": "must not be blank" }
]
```

Missing birth date → **400**

```bash
curl -i -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"Max","lastName":"Musterman"}'
```

```json
"errors": [
  { "field": "birthDate", "code": "required", "message": "must not be null" }
]
```

### Addresses

Replace `{id}` with the `id` of a created user.

Valid German address → **201**

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Berlin","zip_code":"10115","country":"DE"}'
```

German zip code without 5 digits → **400**

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Berlin","zip_code":"123","country":"DE"}'
```

```json
"errors": [
  { "field": "zipCode", "code": "ValidateBeanWith", "message": "German zip code must have 5 digits" }
]
```

Short zip code outside Germany → **201** (the 5-digit rule applies only to `DE`)

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Vienna","zip_code":"123","country":"AT"}'
```

Missing zip code and blank city → **400**

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"","country":"DE"}'
```

```json
"errors": [
  { "field": "city",    "code": "NotBlank",         "message": "must not be blank" },
  { "field": "zipCode", "code": "ValidateBeanWith", "message": "zip code is required" }
]
```

Unknown user → **404**

```bash
curl -i -X POST localhost:8080/users/unknown/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Berlin","zip_code":"10115","country":"DE"}'
```

> With Bean Validation the error code is always `ValidateBeanWith`. Use
> `VluentSpringValidator` if you need the Vluent codes, e.g. for `messages.properties`.
