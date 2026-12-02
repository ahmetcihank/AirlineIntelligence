# Airline Journey Insights

A Spring Boot service that turns raw passenger journey events (offer viewed, booking created,
ancillary offer shown, …) into **signals, insights and suggested actions**, and measures how well
ancillary products (bags, seats, upgrades) are selling per route.

It has two Spring Modulith modules:

| Module | Package | What it does |
|---|---|---|
| **Airline Journey** | `com.journey.airlinejourney` | Event ingest, the `Journey` aggregate, derived signals / insights / actions, flight-level retail insights, journey and overview read APIs. |
| **Ancillary** | `com.journey.ancillary` | Attach rate and leakage per route × days-to-departure band × product type, built on SQL views, plus route-level ancillary insights and suggested actions. |

## Tech stack

Java 21 · Spring Boot 4.1 · Spring Modulith 2.1 · Spring Data JPA · Flyway · PostgreSQL 16 ·
Gradle · JUnit 5 + Testcontainers

## Getting started

### Zero-dependency run (in-memory + seeded demo data)

```bash
SPRING_PROFILES_ACTIVE=demo ./gradlew bootRun
```

The `demo` profile layers on the in-memory store and seeds a deterministic dataset
(`demo.seed=42`), so every restart produces the same journeys. No database needed.

### Run against PostgreSQL

```bash
SPRING_PROFILES_ACTIVE=postgres ./gradlew bootRun
```

Flyway creates the schema. Connection settings come from the environment (defaults in brackets):

| Variable | Default |
|---|---|
| `JOURNEY_DB_URL` | `jdbc:postgresql://localhost:5432/journey` |
| `JOURNEY_DB_USERNAME` | `crmadmin` |
| `JOURNEY_DB_PASSWORD` | `crmadmin` |

### Profiles

| Profile | Persistence | Notes |
|---|---|---|
| `inmemory` (default) | In-memory maps | No datasource, JPA or Flyway. |
| `demo` | In-memory | Adds deterministic demo-data seeding. |
| `postgres` | PostgreSQL via JPA/JDBC | Flyway migrations, `ddl-auto=validate`. |

## API

| Method | Path | Description |
|---|---|---|
| `POST` | `/journey-events` | Ingest a journey event. |
| `GET` | `/journeys` | List journeys. |
| `GET` | `/journeys/{journeyId}` | Journey detail with signals, insights and actions. |
| `GET` | `/overview` | Aggregated overview, including ancillary summary. |
| `GET` | `/flight-retail-insights/{flightKey}` | Retail insights for one flight. |
| `GET` | `/ancillary/attach-rate` | Attach rate by route / DTD band / product type. |
| `GET` | `/ancillary/leakage` | Where ancillary revenue is leaking, with insights and suggested actions. |
| `POST` | `/ancillary/refresh` | Rebuild the ancillary buckets. |

The journey read API is specified in [docs/journey-read-api-spec.md](docs/journey-read-api-spec.md).

## Architecture notes

- DDD / clean-architecture layering inside each module: `domain` → `application` → `infrastructure`
  (REST DTOs, persistence adapters, messaging). Module boundaries are verified by Spring Modulith.
- **Every ancillary rule exists twice**: once in SQL (the views in Flyway `V3`/`V4`) and once in
  Java (`AncillaryBucketCalculator`, `JourneyOutcomeClassifier`). The Java code is the reference;
  parity tests check that the views agree with it. Never change a view without running them:

  ```bash
  ./gradlew test --tests "*Parity*" --tests "*BucketOutcomeSum*"
  ```

## Testing

```bash
./gradlew test
```

PostgreSQL integration tests use Testcontainers and need a running Docker daemon; they all share a
single container. On **Rancher Desktop** the Docker socket is not where Testcontainers looks, and
the Ryuk reaper cannot be reached, so run:

```bash
DOCKER_HOST="unix://$HOME/.rd/docker.sock" \
TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock \
TESTCONTAINERS_RYUK_DISABLED=true \
./gradlew test
```

With Ryuk disabled nothing is auto-cleaned, so check `docker ps` afterwards.

## Project layout

```
src/main/java/com/journey/
  airlinejourney/   journey engine (domain, application, infrastructure, spi)
  ancillary/        attach-rate and leakage module
  demo/             Spring Boot entry point (JourneyInsightsApplication)
src/main/resources/db/migration/   Flyway migrations (V1–V4)
docs/                              API specs
```
