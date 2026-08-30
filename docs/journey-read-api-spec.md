# SPEC — Journey Read API (DDD-Safe) — rev. 2

> Revision notes (rev. 2): reconciled with the actual codebase. The original draft assumed the
> required read paths already existed on the repositories; three of them do not. The new ports are
> now listed explicitly as **allowed additions** (§3), the 404 mechanism is pinned down (§4) because
> the existing exception advice would otherwise turn a not-found into a `400`, the response examples
> are reconciled with the persisted domain model (§1, §2), and the known `flightKey` / insight
> persistence limitations are documented as accepted constraints (§9).

## Goal

Add read-only APIs required by the frontend Journeys screens.

Add only:

    GET /journeys
    GET /journeys/{journeyId}

Do not change existing journey event processing behaviour.

Existing endpoints must continue to work unchanged:

    POST /journey-events
    GET  /flight-retail-insights/{flightKey}
    GET  /overview

---

## Architecture Constraint

Preserve the existing DDD / Clean Architecture structure.

Do NOT:

- add query-specific behaviour to the `Journey` aggregate
- change Journey event processing
- duplicate signal / insight / action derivation rules
- expose JPA entities directly
- make application services depend on REST DTOs
- rebuild Journey state from scratch just for the API if persisted state already exists

These endpoints are read/query use cases only.

Preferred flow:

    Controller
        -> Query Service
        -> Existing repositories
        -> Query/read model
        -> Controller maps to API response DTO

Follow the existing package conventions. Concretely, mirror the Overview slice:

| Layer | Existing reference | New |
| --- | --- | --- |
| Query service | `application/OverviewQueryService` | `application/JourneyQueryService` |
| Read model | `application/OverviewSummary` | `application/JourneySummary`, `application/JourneyDetail` |
| Controller + DTOs | `infrastructure/api/overview/` | `infrastructure/api/journey/` |

---

# 1. Journey List

Add:

    GET /journeys

Return lightweight journey summaries for the Journeys screen.

Response:

```json
[
  {
    "journeyId": "journey-TK2002-101",
    "passengerId": "pax-TK2002-101",
    "journeyStage": "PAYMENT_ISSUE",
    "lastEventType": "PAYMENT_FAILED",
    "flightKey": "TK2002::2026-08-15",
    "lastUpdatedAt": "2026-08-23T18:20:00Z"
  }
]
```

Field mapping (the JSON names differ from the domain field names — this is deliberate and the
mapping is fixed):

| JSON field | Source | Nullable |
| --- | --- | --- |
| `journeyId` | `Journey.getJourneyId()` | no |
| `passengerId` | `Journey.getPassengerId()` | no |
| `journeyStage` | `Journey.getCurrentStage()` | no |
| `lastEventType` | `Journey.getLastEventType()` | **yes** (journey created but no event applied yet) |
| `flightKey` | `Journey.getFlightContext().flightKey()` | **yes** — see §9.1 |
| `lastUpdatedAt` | `Journey.getUpdatedAt()` | no |

`flightKey` is a formatting of already-persisted fields (`flight_number` + `departure_date`), not a
new derivation. It is `null` whenever either part is missing.

Do not invent new domain state for the UI.

**Ordering is mandatory, not best-effort:** most recently updated first, ordered by `updatedAt`
descending with `journeyId` ascending as a deterministic tie-breaker. Both persistence
implementations support this, so there is no "where possible" escape hatch.

---

# 2. Journey Detail

Add:

    GET /journeys/{journeyId}

Return the persisted state and intelligence belonging to one journey.

```json
{
  "journeyId": "journey-TK2002-101",
  "passengerId": "pax-TK2002-101",
  "state": {
    "journeyStage": "PAYMENT_ISSUE",
    "basketStatus": "HAS_ITEMS",
    "paymentStatus": "FAILED",
    "bookingStatus": "NOT_BOOKED",
    "lastEventType": "PAYMENT_FAILED",
    "lastEventTime": "2026-08-23T18:20:00Z",
    "startedAt": "2026-08-23T18:10:00Z",
    "lastUpdatedAt": "2026-08-23T18:20:00Z"
  },
  "context": {
    "flightKey": "TK2002::2026-08-15",
    "flightNumber": "TK2002",
    "origin": "IST",
    "destination": "LHR",
    "departureDate": "2026-08-15",
    "salesChannel": "WEB"
  },
  "events": [
    { "eventId": "evt-1", "eventType": "FLIGHT_SEARCHED", "occurredAt": "2026-08-23T18:10:00Z" },
    { "eventId": "evt-2", "eventType": "PAYMENT_FAILED",  "occurredAt": "2026-08-23T18:20:00Z" }
  ],
  "signals": [
    {
      "signalId": "sig-1",
      "signalType": "PAYMENT_FRICTION_DETECTED",
      "sourceEventType": "PAYMENT_FAILED",
      "detectedAt": "2026-08-23T18:20:00Z",
      "confidence": 0.9,
      "reason": "Payment failed"
    }
  ],
  "insights": [
    {
      "insightId": "ins-1",
      "type": "PAYMENT_FRICTION",
      "businessImpact": "REVENUE_AT_RISK",
      "severity": "HIGH",
      "sourceSignalId": "sig-1",
      "detectedAt": "2026-08-23T18:20:00Z",
      "explanation": "…",
      "flightKey": "TK2002::2026-08-15"
    }
  ],
  "suggestedActions": [
    {
      "actionId": "act-1",
      "actionType": "OFFER_ALTERNATIVE_PAYMENT",
      "sourceInsightId": "ins-1",
      "suggestedAt": "2026-08-23T18:20:00Z",
      "reason": "…"
    }
  ]
}
```

The response exposes **every persisted field** of the underlying records — the original draft's
example showed a trimmed `state` (stage + last event only) and signals reduced to `type`, which
contradicted its own "must follow the current domain model" rule. Full field sets are returned; the
frontend picks what it needs.

`passengerId` is not repeated inside `signals` / `insights` / `suggestedActions` — it is already at
the top level and identical for every child record.

## 2.1 Event history

- Source: `JourneyEventHistoryRepository.findRecentByJourney(passengerId, journeyId, limit)`.
- `limit` is a required parameter on that port. Use a query-service constant
  `MAX_EVENT_HISTORY = 50`, declared alongside the existing `OverviewQueryService.RECENT_*_LIMIT`
  constants.
- **Order: chronological ascending** (oldest first). This is what both implementations of
  `findRecentByJourney` already return — the JPA one queries `…OrderByOccurredAtDescSeqDesc` for the
  limit and then reverses. Do not re-sort in the query service.
- When a journey has more than `MAX_EVENT_HISTORY` events, the **most recent 50** are returned
  (still ascending among themselves). This truncation is intentional; do not add pagination.

## 2.2 Child record ordering

| Collection | Order |
| --- | --- |
| `events` | `occurredAt` ascending (repository guarantee) |
| `signals` | `detectedAt` ascending |
| `insights` | `detectedAt` ascending |
| `suggestedActions` | `suggestedAt` ascending (repository already guarantees this) |

For the **new** repository method (`JourneyInsightRepository.findByJourneyId`, §3.2) the ordering is
part of the method contract and belongs in the adapter — matching how
`SuggestedActionRepository.findByPassengerIdAndJourneyId` already behaves.

`JourneySignalRepository.findByJourneyId` is an **existing** method with no ordering guarantee, and
§8 forbids changing existing repository behaviour. Sort signals in the query service instead.

---

# 3. Data Sources

Reuse the existing repositories responsible for: `Journey`, `JourneyEventHistory`, `JourneySignal`,
`JourneyInsight`, `SuggestedAction`.

Do **not** introduce a new `JourneyDetailsRepository`. Do **not** perform new derivation. The API
must only expose already-persisted results.

## 3.1 Read paths that already exist

| Need | Existing port method |
| --- | --- |
| journey by id | `JourneyRepository.findByJourneyId` |
| event history | `JourneyEventHistoryRepository.findRecentByJourney` |
| signals | `JourneySignalRepository.findByJourneyId` |
| suggested actions | `SuggestedActionRepository.findByPassengerIdAndJourneyId` |

## 3.2 Read paths that must be ADDED (explicitly in scope)

Two ports have no usable read path for these endpoints. Adding them is **required and allowed**:

1. `JourneyRepository.findAllOrderedByUpdatedAtDesc()` → `List<Journey>`
   — there is currently no way to list journeys at all (`findByJourneyId` / `save` / `count` only).

2. `JourneyInsightRepository.findByJourneyId(String journeyId)` → `List<JourneyInsight>`
   — the port currently only exposes `findByFlightKey` and `countByFlightKeyAndType`.
   **Do not try to satisfy the detail endpoint with `findByFlightKey`**: it returns insights for
   *every* journey on that flight, and returns nothing at all when the journey has no flight key.

Each new port method must be implemented **twice** — the repositories are profile-switched:

| Port | In-memory (`inmemory`, default) | JPA (`postgres`) |
| --- | --- | --- |
| `JourneyRepository` | `InMemoryJourneyRepository` | `JpaJourneyRepository` + `JourneyJpaRepository` |
| `JourneyInsightRepository` | `InMemoryJourneyInsightRepository` | `JpaJourneyInsightRepository` + `JourneyInsightJpaRepository` |

No other port may gain new methods.

## 3.3 Schema

Add one additive Flyway migration for the indexes the new queries need:

- `journey_insight (journey_id)` — supports the new `findByJourneyId`.
- `journey (updated_at DESC, journey_id)` — supports the list ordering.

Additive only; do not modify `V1__init_journey_engine.sql`.

---

# 4. Not Found Behaviour

`GET /journeys/{journeyId}` returns **HTTP 404** with an empty body when the journey does not exist.
Do not return an empty Journey object.

**Mechanism is prescribed.** The query service returns `Optional<JourneyDetail>` and the controller
maps empty to `ResponseEntity.notFound().build()`.

Do **not** signal not-found by throwing `IllegalArgumentException`. The existing global
`@RestControllerAdvice` (`infrastructure/api/JourneyEventApiExceptionHandler`) maps that exception to
**400 Bad Request** with a `JourneyEventProcessingResponse.failedValidation()` body — a missing
journey would silently come back as a validation failure of the wrong shape. Do not modify or widen
that advice.

---

# 5. Performance

For `GET /journeys`: do not load event history, signals, insights or suggested actions for any
journey. The list endpoint reads the `journey` table/map only — **exactly one repository call**.

Full related data is loaded only for `GET /journeys/{journeyId}`, which issues a bounded, fixed
number of repository calls (1 journey + 4 child lookups) regardless of data size.

Avoid obvious N+1 query patterns. The realistic N+1 risk here is trying to build the list endpoint by
looping over journeys and fetching children per journey — that is forbidden by the previous
paragraph.

The current demo dataset is small, so do not introduce pagination or additional framework complexity
yet.

---

# 6. Read-Only Behaviour

Both endpoints must have no side effects. They must NOT:

- publish events
- update Journey state
- derive signals / insights / suggested actions
- trigger flight aggregation

Annotate both query methods `@Transactional(readOnly = true)`, matching `OverviewQueryService`.

**Explicitly forbidden:** `PassengerJourneyStateRepository.findOrCreate(...)`. It writes. These
endpoints read journeys through `JourneyRepository` only — `PassengerJourneyState` is the event
processing pipeline's projection and is not part of this feature.

---

# 7. API DTOs

REST response DTOs belong in `infrastructure/api/journey/`, as records with a static `from(...)`
factory — the same shape as `OverviewResponse.from(OverviewSummary)`.

Application query results (`JourneySummary`, `JourneyDetail`) must remain HTTP-independent: they may
reference domain types (as `OverviewSummary` already references `FlightRetailInsight` and
`JourneyEvent`) but must not reference REST DTOs and must carry no Jackson annotations. Do not
annotate application or domain models with Jackson annotations for these endpoints. Do not return
persistence entities from controllers.

---

# 8. Explicit Non-Goals

Do NOT add: `GET /live-events`, passenger search API, filtering API, pagination, sorting parameters,
new journey derivation logic, new domain enums, new aggregate behaviour, frontend changes.

Do not refactor unrelated backend code. In particular, do not change the behaviour of any *existing*
repository method while adding the new ones.

---

# 9. Accepted Constraints (do not "fix" these here)

These are pre-existing behaviours the read API inherits. They are documented so the response shape is
not mistaken for a bug, and so nobody "corrects" them inside this scope.

**9.1 `flightKey` is nullable.** `FlightContext.flightKey()` returns `null` unless *both*
`flightNumber` and `departureDate` are known. A journey that has only searched (no flight selected)
has no flight key. Both `flightKey` in the list response and `context.flightKey` in the detail
response may be `null`.

**9.2 Insights without a flight key are never persisted.** Both `InMemoryJourneyInsightRepository`
and `JpaJourneyInsightRepository` return early from `save(...)` when `insight.flightKey()` is blank
(the in-memory store is keyed by flight key, and `journey_insight.flight_key` is `NOT NULL`).
Consequently `insights` will be an empty array for such journeys even though the derivation ran.
This is existing behaviour and is out of scope to change.

**9.3 Empty collections, not nulls.** `events`, `signals`, `insights` and `suggestedActions` are
always present as arrays, empty when there is nothing persisted.

---

# 10. Tests

| Level | File | Covers |
| --- | --- | --- |
| Application | `application/JourneyQueryServiceTest` | list ordering, summary mapping, detail composition, `Optional.empty()` for unknown id, read-only (no writes), event limit |
| Delivery | `infrastructure/api/journey/JourneyControllerTest` | read-model → DTO mapping, 200 + body, 404 on empty `Optional` |
| Persistence (in-memory) | extend existing repository tests | new `findAllOrderedByUpdatedAtDesc` ordering, `findByJourneyId` insight filtering |
| Persistence (Postgres IT) | `JourneyRepositoryIT`, `JourneyEngineRepositoriesIT` | both new port methods against real SQL, incl. the new index migration validating |

Postgres ITs require a running Docker daemon (`AbstractPostgresIntegrationTest` / Testcontainers).

---

# Acceptance Criteria

- [ ] `GET /journeys` exists and returns lightweight journey summaries.
- [ ] `GET /journeys` issues exactly one repository call and loads no child data.
- [ ] Journeys are ordered `updatedAt` descending, `journeyId` ascending as tie-breaker — verified by test.
- [ ] `GET /journeys/{journeyId}` exists.
- [ ] Journey detail includes the full persisted state (stage, basket, payment, booking, last event, timestamps).
- [ ] Journey detail includes event history, ascending, capped at `MAX_EVENT_HISTORY`.
- [ ] Existing signals, insights and suggested actions are returned with their full persisted fields.
- [ ] Journey/flight/channel context is returned where available; `flightKey` may be `null` (§9.1).
- [ ] Missing journey returns HTTP 404 with an empty body — **not** 400 from the existing advice.
- [ ] No domain derivation is performed by either endpoint.
- [ ] `Journey` aggregate behaviour is unchanged.
- [ ] Exactly two new port methods added, each implemented in both the in-memory and JPA adapters.
- [ ] `PassengerJourneyStateRepository.findOrCreate` is not called by either endpoint.
- [ ] Application layer does not depend on REST DTOs; no Jackson annotations outside `infrastructure/api`.
- [ ] JPA entities are not exposed.
- [ ] Existing endpoints remain unchanged.
- [ ] Existing tests continue to pass.
- [ ] New query API tests pass.
