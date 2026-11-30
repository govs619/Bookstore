# Bookstore

A Spring Boot REST API kata project for a simple online bookstore.

## Prerequisites

- Java 21
- Maven 3.8 or later
- Internet access for Maven dependencies

## Build and run

```powershell
mvn clean install
mvn spring-boot:run
```

The application starts on `http://localhost:8080` by default.

## Local interfaces

- Swagger UI: http://localhost:8080/swagger-ui.html
- H2 console: http://localhost:8080/h2-console
- API base: http://localhost:8080/api/v1
- H2 JDBC URL: `jdbc:h2:mem:bookstoredb`
- H2 username: `admin`
- H2 password: use the value from `src/main/resources/application.properties`

The H2 database is in-memory; data resets whenever the application restarts. Demo data is loaded from `schema.sql` and `data.sql`.

## Demo credentials

All demo passwords are `password`.

- Admin: `admin@bookstore.com`
- User: `aarav@bookstore.com`
- User: `priya@bookstore.com`

API endpoints use HTTP Basic Authentication.

When placing an order, include an `Idempotency-Key` header with a UUID, for example: `Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000`.
