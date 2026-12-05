# Vluent Spring Boot example

A Spring Boot application that shows the two ways to use [Vluent](../README.md) with `@Valid`:

| Endpoint                     | Integration                          | Rules                                                     |
|------------------------------|--------------------------------------|-----------------------------------------------------------|
| `POST /users`                | `VluentSpringValidator`              | `UserValidator`: user must be at least 18                 |
| `POST /users/{id}/address`   | `@ValidateBeanWith` (JSR 303)        | `AddressValidator`: zip code required; 5 digits if country is `DE` |
| `GET /users`                 | –                                    | –                                                         |

Standard annotations (`@NotBlank`) are validated together with the Vluent rules.
Data is kept in memory.

## Run

The example uses the current snapshot of Vluent. From the repository root:

```bash
./mvnw install
cd example
./mvnw spring-boot:run
```

The application listens on `http://localhost:8080`.

## Try it

A validation failure returns `400 Bad Request`. The error messages are written to the
application log.

### Users

Valid user → **201**. The response contains the user's `id`.

```bash
curl -i -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"Max","lastName":"Musterman","birthDate":"1990-01-01"}'
```

Younger than 18 → **400** (`UserValidator`)

```bash
curl -i -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"Kid","lastName":"Musterman","birthDate":"2020-01-01"}'
```

Blank first name and younger than 18 → **400** with 2 errors (`@NotBlank` and `UserValidator`)

```bash
curl -i -X POST localhost:8080/users -H 'Content-Type: application/json' \
  -d '{"firstName":"","lastName":"Musterman","birthDate":"2020-01-01"}'
```

List users → **200**

```bash
curl -i localhost:8080/users
```

### Addresses

Replace `{id}` with the `id` of a created user.

Valid German address → **201**

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Berlin","zip_code":"10115","country":"DE"}'
```

German zip code without 5 digits → **400** (`AddressValidator`)

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Berlin","zip_code":"123","country":"DE"}'
```

Short zip code outside Germany → **201** (the 5-digit rule applies only to `DE`)

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Vienna","zip_code":"123","country":"AT"}'
```

Missing zip code and blank city → **400** (`AddressValidator` and `@NotBlank`)

```bash
curl -i -X POST localhost:8080/users/{id}/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"","country":"DE"}'
```

Unknown user → **404**

```bash
curl -i -X POST localhost:8080/users/unknown/address -H 'Content-Type: application/json' \
  -d '{"street":"Main 1","city":"Berlin","zip_code":"10115","country":"DE"}'
```
