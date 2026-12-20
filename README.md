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

Pagination defaults are set in `application.properties`
(`spring.data.web.pageable.default-page-size=20`, `spring.data.web.pageable.max-page-size=100`).

Health check: `GET /actuator/health`.

## Testing

```bash
./gradlew test
```

Docker must be running: repository and integration tests use a real PostgreSQL via Testcontainers.

### Test coverage

Coverage is measured with JaCoCo. `./gradlew test` also generates the report:

- HTML: `build/reports/jacoco/test/html/index.html`
- XML (for CI tools such as Sonar or Codecov): `build/reports/jacoco/test/jacocoTestReport.xml`

`./gradlew check` (and therefore `./gradlew build`) fails if coverage drops below **90% of lines** or
**80% of branches**. Lombok-generated code (`lombok.config`) and the `main` class are excluded.

- `DeviceTest` – domain rules (unit)
- `DeviceServiceTest` – service logic with a mocked repository (unit)
- `DeviceControllerTest` – web layer: request validation, status codes, error mapping (`@WebMvcTest`)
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
├── device          DeviceService (use cases)
│   ├── domain      Device entity (domain rules + JPA mapping), DeviceState, DeviceRepository,
│   │               DeviceSpecifications (composable query filters)
│   ├── exception   Domain exceptions (not found, in use, invalid)
│   └── api         REST controller, OpenAPI contract (DeviceApi), DTOs, device error mapping
└── common
    ├── api         Global exception handler (Problem Details)
    └── config      OpenAPI metadata
```

The code is organised by feature (`device`) and, within it, by role. The `Device` JPA entity is also
the domain model: the domain rules live in it, so they hold for every use case. If the domain grows,
it could be split into a pure domain model plus a separate JPA entity and mapper.

## Known limitations and future improvements

- **"Created/Updated/Deleted device" log lines are written before commit.** `DeviceService` relies on `save`
  and dirty checking, so the SQL runs when the transaction commits, after the log line. If the commit
  fails, the log shows the change as done, immediately followed by an ERROR from the global exception
  handler (or a `409` for a concurrent modification).
  `saveAndFlush` would narrow this gap and an after-commit hook (`@TransactionalEventListener`) would
  close it, but logs and the database are separate systems and can never be kept perfectly in sync.
  Anything that must be reliable (audit trail, events for other services) should be written in the
  same transaction as the data (audit table / transactional outbox).
- **No audit trail for deletions (or updates).** A deleted device is removed permanently; only a log
  line remains. For production, record changes in the same transaction as the data, e.g. a
  `device_audit` table (operation, previous values, timestamp, actor) or Hibernate Envers, which keeps
  revision tables automatically. Soft delete (`deleted_at` column) is an alternative when devices must
  be restorable, at the cost of filtering every query. Recording the actor requires authentication,
  which the API does not have yet. Audit data grows without bound, so it needs a retention policy:
  how long records must be kept (business, legal or compliance requirements), and a scheduled job to
  purge or archive older entries (e.g. to cold storage), with an index on the audit timestamp to keep
  that cleanup cheap. Audit records may contain personal data, so retention must also respect
  data-protection rules such as GDPR.
- **Indexes.** `creation_time` (default listing order) and `lower(brand)` (case-insensitive brand
  filter; the specification compares `lower(brand)` explicitly so the index always matches) are indexed. `state` is
  deliberately not indexed: with only three values an index is rarely selective enough to be used.
  Add one (or a partial index per state) if query plans on real data show a benefit.
- **Entity equality.** `Device` uses Java's default `equals`/`hashCode`, which is correct within a
  persistence context. If devices get relationships or are kept in `Set`s across transactions, add an
  id-based `equals`/`hashCode` by hand (not Lombok's `@EqualsAndHashCode`/`@Data`).
- **Optimistic locking is not exposed to clients.** Concurrent updates are detected via the entity's
  `@Version` and returned as `409`, but clients cannot send the version they last read. Exposing it as
  an `ETag` and requiring `If-Match` on `PUT`/`PATCH` (returning `412` on mismatch) would prevent lost
  updates between a client's read and its write.
- **Offset pagination.** Listing uses page/size (`LIMIT/OFFSET`) with a total count, which gets slower
  on deep pages of very large tables. Cursor-based (keyset) pagination would scale better.
- **Sorting by name/brand is case-sensitive** and follows the database collation.
- **Unknown request fields are ignored.** Only `creationTime` is explicitly rejected on update; other
  unknown fields (e.g. `id`) are silently ignored.
- **Observability.** Add a request/correlation id to every log line and enable structured (JSON) logs
  (`logging.structured.format.console`) for production.
