# Device Service

REST API for creating and managing device resources, built with Spring Boot and PostgreSQL.

## Features

| Requirement                               | Implementation                                                            |
|-------------------------------------------|---------------------------------------------------------------------------|
| Create a device                           | `POST /api/v1/devices`                                                    |
| Fully / partially update a device         | `PUT` and `PATCH /api/v1/devices/{id}` (PATCH uses JSON Merge Patch)      |
| Fetch a single device                     | `GET /api/v1/devices/{id}`                                                |
| Fetch all devices                         | `GET /api/v1/devices` (paginated and sortable)                            |
| Fetch devices by brand / by state         | `GET /api/v1/devices?brand=…&state=…` (filters can be combined)           |
| Delete a device                           | `DELETE /api/v1/devices/{id}`                                             |
| Domain validations                        | Enforced in the `Device` entity, mapped to `400` / `409` responses        |
| API documentation                         | OpenAPI 3 / Swagger UI, committed as [`docs/openapi.yaml`](docs/openapi.yaml) |
| Persistence (non in-memory)               | PostgreSQL, schema managed by Liquibase                                   |
| Containerized                             | Multi-stage `Dockerfile` and `compose.yaml` (application + PostgreSQL)    |
| Test coverage                             | Unit, web-layer, repository and integration tests; JaCoCo with minimums   |

Full endpoint details (parameters, schemas, status codes, examples) are in the
[API documentation](#api-documentation).

## Domain

| Field          | Description                                   |
|----------------|-----------------------------------------------|
| `id`           | UUID, generated on creation                   |
| `name`         | Required, max 100 characters                  |
| `brand`        | Required, max 100 characters                  |
| `state`        | `AVAILABLE`, `IN_USE` or `INACTIVE`           |
| `creationTime` | Set once on creation (UTC), never updated     |

Domain rules (enforced in the `Device` entity, so they hold for every use case):

- Creation time cannot be updated.
- Name and brand cannot be updated while the device is `IN_USE`. The rule is checked against the
  device's current state, so a single request cannot release a device and rename it at the same time.
- Devices that are `IN_USE` cannot be deleted.

## Tech stack

- Java 25, Spring Boot 4.2 (Spring Web MVC, Spring Data JPA, Bean Validation, Actuator)
- PostgreSQL 17, schema managed by Liquibase
- springdoc-openapi (OpenAPI 3 spec + Swagger UI)
- Lombok
- JUnit 5, Mockito, Testcontainers (PostgreSQL), JaCoCo
- Docker / Docker Compose

## Prerequisites

- **Docker** – to run the application with Docker Compose, and for the tests (Testcontainers).
- **JDK 25** – only to build, test or run the application outside Docker. The Docker build compiles
  the application inside the container, so `docker compose up` needs no local JDK.

## Running

### With Docker Compose (application + PostgreSQL)

```bash
docker compose up --build
```

The API is available at `http://localhost:8080`, Swagger UI at
`http://localhost:8080/swagger-ui.html`. Stop with `docker compose down` (add `-v` to also remove the
database volume).

### Locally with Gradle

Against a throw-away PostgreSQL container (Testcontainers, no setup needed):

```bash
./gradlew bootTestRun
```

Against a persistent database, e.g. only the PostgreSQL service from the compose file:

```bash
docker compose up -d postgres
./gradlew bootRun
```

### Configuration

| Environment variable | Default                                    |
|----------------------|--------------------------------------------|
| `DB_URL`             | `jdbc:postgresql://localhost:5432/devices` |
| `DB_USERNAME`        | `devices`                                  |
| `DB_PASSWORD`        | `devices`                                  |
| `LOG_LEVEL`          | `INFO` (application log level)             |

Pagination defaults are set in `application.properties`
(`spring.data.web.pageable.default-page-size=20`, `spring.data.web.pageable.max-page-size=100`).

### Health checks

- `GET /actuator/health` – overall health, including the database connection
- `GET /actuator/health/liveness` and `GET /actuator/health/readiness` – probes for container
  orchestrators such as Kubernetes

## Testing

```bash
./gradlew test     # run all tests and generate the coverage report
./gradlew build    # tests + coverage check + executable jar
```

Docker must be running: repository and integration tests use a real PostgreSQL via Testcontainers.

| Test class                  | Scope                                                                         |
|-----------------------------|-------------------------------------------------------------------------------|
| `DeviceTest`                | Domain rules (unit)                                                           |
| `DeviceServiceTest`         | Service logic with a mocked repository (unit)                                 |
| `DeviceControllerTest`      | Web layer: request validation, status codes, error mapping (`@WebMvcTest`)    |
| `DeviceRepositoryTest`      | JPA mapping, Liquibase schema and query specifications against PostgreSQL     |
| `DeviceApiIntegrationTest`  | Full stack, from HTTP request to database                                     |
| `OpenApiDocumentationTest`  | OpenAPI spec and Swagger UI are served; exports the spec to `docs/openapi.yaml` |

### Test coverage

Coverage is measured with JaCoCo. `./gradlew test` also generates the report:

- HTML: `build/reports/jacoco/test/html/index.html`
- XML (for CI tools such as Sonar or Codecov): `build/reports/jacoco/test/jacocoTestReport.xml`

`./gradlew check` (and therefore `./gradlew build`) fails if coverage drops below **90% of lines** or
**80% of branches**. Lombok-generated code (`lombok.config`) and the `main` class are excluded.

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
`DeviceApi` and the request/response types in `device.api`.

## Design decisions

- **Domain rules in the entity.** `Device` enforces its own invariants (`update`, `assertDeletable`),
  so no use case can bypass them. The service orchestrates; the controller only maps HTTP.
- **Errors as RFC 9457 Problem Details** (`application/problem+json`). Validation errors list each
  invalid field under `errors`; unexpected errors return a generic `500` and are logged with the stack
  trace, so internal details never reach the client.
- **Validation in two layers.** Bean Validation on requests gives field-level `400`s before any
  business logic runs; the entity re-checks its invariants. Validation annotations are declared on the
  `DeviceApi` interface rather than the controller, because Hibernate Validator rejects implementations
  that add parameter constraints.
- **PUT vs PATCH.** `PUT` replaces all updatable fields (all required). `PATCH` follows JSON Merge Patch
  (RFC 7396): only fields present are changed; `null` is rejected because every field is required.
  `creationTime` in an update body is rejected with `400` rather than silently ignored.
- **Optimistic locking.** A `@Version` column detects concurrent modifications; conflicting updates or
  deletes return `409` instead of silently overwriting data.
- **Pagination by default.** Listing is always paginated (default 20, max 100), newest first, and only
  whitelisted fields are sortable. Filters are composed with JPA Specifications, so new filters do not
  multiply repository methods.
- **Schema owned by Liquibase.** Hibernate only validates the mapping (`ddl-auto=validate`); every
  schema change is a versioned changeset.
- **Tests against the real database.** Repository and integration tests use PostgreSQL via
  Testcontainers instead of an in-memory database, so SQL, constraints and indexes are tested as they
  run in production.

## Project structure

```
org.cl.deviceservice
├── device          DeviceService (use cases)
│   ├── domain      Device entity (domain rules + JPA mapping), DeviceState, DeviceRepository,
│   │               DeviceSpecifications (composable query filters)
│   ├── exception   Domain exceptions (not found, in use, invalid)
│   └── api         REST controller, OpenAPI contract (DeviceApi), DTOs, device error mapping
└── common
    ├── api         Global exception handler (Problem Details), page response
    └── config      OpenAPI metadata
```

The code is organised by feature (`device`) and, within it, by role. The `Device` JPA entity is also
the domain model: the domain rules live in it, so they hold for every use case. If the domain grows,
it could be split into a pure domain model plus a separate JPA entity and mapper.

## Known limitations and future improvements

### Security

- **No authentication or authorization.** Anyone who can reach the API can change or delete devices.
  For production, add Spring Security (e.g. OAuth2 resource server with JWT) and role-based access,
  for example read-only vs. write access.
- **Credentials in `compose.yaml`.** The database password is hard-coded for local use. In real
  environments, inject it from a secret store (Docker/Kubernetes secrets, Vault, cloud secret manager).

### Data and auditing

- **No audit trail for deletions (or updates).** A deleted device is removed permanently; only a log
  line remains. For production, record changes in the same transaction as the data, e.g. a
  `device_audit` table (operation, previous values, timestamp, actor) or Hibernate Envers, which keeps
  revision tables automatically. Soft delete (`deleted_at` column) is an alternative when devices must
  be restorable, at the cost of filtering every query. Recording the actor requires authentication.
  Audit data grows without bound, so it needs a retention policy: how long records must be kept
  (business, legal or compliance requirements), and a scheduled job to purge or archive older entries
  (e.g. to cold storage), with an index on the audit timestamp to keep that cleanup cheap. Audit
  records may contain personal data, so retention must also respect data-protection rules such as GDPR.
- **Log lines are written before commit.** `DeviceService` relies on `save` and dirty checking, so
  the SQL runs when the transaction commits, after the "Created/Updated/Deleted device" log line. If
  the commit fails, the log shows the change as done, immediately followed by an ERROR from the global
  exception handler (or a `409` for a concurrent modification). `saveAndFlush` would narrow this gap
  and an after-commit hook (`@TransactionalEventListener`) would close it, but logs and the database
  are separate systems and can never be kept perfectly in sync. Anything that must be reliable
  (audit trail, events for other services) belongs in the same transaction as the data.
- **No uniqueness rule.** Two devices may have the same name and brand. If the business requires
  uniqueness (e.g. by serial number), add a unique constraint and map violations to `409`.
- **Entity equality.** `Device` uses Java's default `equals`/`hashCode`, which is correct within a
  persistence context. If devices get relationships or are kept in `Set`s across transactions, add an
  id-based `equals`/`hashCode` by hand (not Lombok's `@EqualsAndHashCode`/`@Data`).

### API

- **Optimistic locking is not exposed to clients.** Concurrent updates are detected via `@Version`
  and returned as `409`, but clients cannot send the version they last read. Exposing it as an `ETag`
  and requiring `If-Match` on `PUT`/`PATCH`/`DELETE` (returning `412` on mismatch) would prevent lost
  updates between a client's read and its write.
- **Unknown request fields are ignored.** Only `creationTime` is explicitly rejected on update; other
  unknown fields (e.g. `id`) are silently ignored.
- **Sorting by name/brand is case-sensitive** and follows the database collation.

### Performance

- **Indexes.** `creation_time` (default listing order) and `lower(brand)` (case-insensitive brand
  filter; the specification compares `lower(brand)` explicitly so the index always matches) are
  indexed. `state` is deliberately not indexed: with only three values an index is rarely selective
  enough to be used. Add one (or a partial index per state) if query plans on real data show a benefit.
- **Offset pagination.** Listing uses page/size (`LIMIT/OFFSET`) with a total count, which gets slower
  on deep pages of very large tables. Cursor-based (keyset) pagination would scale better.

### Operations

- **No CI pipeline.** A workflow (e.g. GitHub Actions) running `./gradlew build` and building the
  Docker image on every push would enforce tests and coverage automatically.
- **Observability.** Add a request/correlation id to every log line, enable structured (JSON) logs
  (`logging.structured.format.console`), and export metrics/traces (Micrometer, OpenTelemetry).
