# Device Service

REST API for creating and managing device resources.

## Tech stack

- Java 25, Spring Boot 4.2 (Spring Web MVC, Spring Data JPA, Bean Validation, Actuator)
- springdoc-openapi (OpenAPI 3 spec + Swagger UI)
- PostgreSQL 17, schema managed by Liquibase
- Lombok
- JUnit 5, Mockito, Testcontainers (PostgreSQL)
- Docker / Docker Compose

## Domain

| Field          | Description                                   |
|----------------|-----------------------------------------------|
| `id`           | UUID, generated on creation                   |
| `name`         | Required, max 100 characters                  |
| `brand`        | Required, max 100 characters                  |
| `state`        | `AVAILABLE`, `IN_USE` or `INACTIVE`           |
| `creationTime` | Set once on creation (UTC), never updated     |

Domain rules (enforced in the `Device` entity):

- Creation time cannot be updated.
- Name and brand cannot be updated while the device is `IN_USE`. The rule is checked against the
  device's current state, so a single request cannot release a device and rename it at the same time.
- Devices that are `IN_USE` cannot be deleted.

## Running

### With Docker Compose (application + PostgreSQL)

```bash
docker compose up --build
```

The API is available at `http://localhost:8080`. Stop with `docker compose down`
(add `-v` to also remove the database volume).

### Locally with Gradle

Requires JDK 25 and Docker (for the Testcontainers-based PostgreSQL):

```bash
./gradlew bootTestRun
```

This starts the application against a throw-away PostgreSQL container. To use an existing database
instead, run `./gradlew bootRun` with the configuration below.

### Configuration

| Environment variable | Default                                    |
|----------------------|--------------------------------------------|
| `DB_URL`             | `jdbc:postgresql://localhost:5432/devices` |
| `DB_USERNAME`        | `devices`                                  |
| `DB_PASSWORD`        | `devices`                                  |
| `LOG_LEVEL`          | `INFO` (application log level)             |

Health check: `GET /actuator/health`.

## Testing

```bash
./gradlew test
```

Docker must be running: repository and integration tests use a real PostgreSQL via Testcontainers.

- `DeviceTest` – domain rules (unit)
- `DeviceServiceTest` – service logic with a mocked repository (unit)
- `DeviceControllerTest` – web layer: request validation, status codes, error format (`@WebMvcTest`)
- `DeviceRepositoryTest` – JPA mapping, Liquibase schema and queries against PostgreSQL (`@DataJpaTest`)
- `DeviceApiIntegrationTest` – full stack from HTTP request to database
- `OpenApiDocumentationTest` – the OpenAPI spec and Swagger UI are served; exports the spec to `docs/openapi.yaml`

## API documentation

The API is documented with OpenAPI 3, generated from the code by springdoc-openapi, so it always
matches the implementation. With the application running:

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI spec (JSON): http://localhost:8080/v3/api-docs
- OpenAPI spec (YAML): http://localhost:8080/v3/api-docs.yaml

The spec is also committed as [`docs/openapi.yaml`](docs/openapi.yaml), so it can be read, reviewed
or used for client generation without running the service. It is regenerated from the code every time
the tests run (`./gradlew test`); commit it together with any API change so the diff shows how the
contract changed.

Endpoint descriptions, request/response schemas, examples and error responses are defined in
`DeviceApi` and the request/response records in `device.api`.

## Project structure

```
org.cl.deviceservice
├── device          Device entity, state, repository, service, domain exceptions
│   └── api         REST controller, OpenAPI contract (DeviceApi), request/response DTOs
└── common
    ├── api         Global exception handler (Problem Details)
    └── config      OpenAPI metadata
```

The code is organised by feature (`device`), with the HTTP layer in its own `api` sub-package.

## Known limitations and future improvements

- **"Created device" log line is written before commit.** `DeviceService.create` uses `save`, so the
  INSERT runs when the transaction commits, after the log line. If the commit fails, the log shows the
  device as created, immediately followed by an ERROR from the global exception handler.
  `saveAndFlush` would narrow this gap and an after-commit hook (`@TransactionalEventListener`) would
  close it, but logs and the database are separate systems and can never be kept perfectly in sync.
  Anything that must be reliable (audit trail, events for other services) should be written in the
  same transaction as the data (audit table / transactional outbox).
- **Indexes for filtering.** No indexes beyond the primary key yet. When the "fetch by brand / state"
  endpoints are added: a functional index on `lower(brand)` (case-insensitive search), and an index on
  `state` only if query plans show it is used (low selectivity).
- **Entity equality.** `Device` uses Java's default `equals`/`hashCode`, which is correct within a
  persistence context. If devices get relationships or are kept in `Set`s across transactions, add an
  id-based `equals`/`hashCode` by hand (not Lombok's `@EqualsAndHashCode`/`@Data`).
- **Domain validation errors.** `IllegalArgumentException` from the entity is mapped to `400`. A
  dedicated domain exception would avoid turning unrelated `IllegalArgumentException`s into `400`.
- **Observability.** Add a request/correlation id to every log line and enable structured (JSON) logs
  (`logging.structured.format.console`) for production.
