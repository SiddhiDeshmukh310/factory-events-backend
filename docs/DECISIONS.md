# Architecture & Technical Design Decisions

## 1. Deduplication, Update & Stale Event Rules

### Idempotent Ingestion
- **Event Identifier**: Every event has a unique business key `eventId`.
- **Payload Hash (SHA-256)**: Payload identity is computed using SHA-256 hash across `(eventId|machineId|durationMs|defectCount)` formatted in hex. Java's `String.hashCode()` was replaced because it is 32-bit (collision prone) and non-portable across JVM architectures.
- **Duplicate Payload**: If an incoming event matches an existing record's `eventId` AND has an identical `payloadHash`, it is **deduplicated (ignored)**.

### Stale Update Rejection (Machine Event Time Order)
- **Rule**: Updates must respect machine event generation order (`eventTime`).
- **Condition**: If an incoming event has `req.eventTime.isBefore(existing.getEventTime())`, it represents an out-of-order stale update and is **rejected**.
- **Equal/Newer Event Time**: If `req.eventTime` is equal to or newer than `existing.getEventTime()` with a modified payload (e.g., corrected `defectCount`), the existing database record is **updated**.

---

## 2. Concurrency Control & Database Idempotency

### Problem (Check-Then-Insert Race Window)
In high-throughput distributed environments, multiple threads processing batch ingestion simultaneously can send identical `eventId`s at the exact same millisecond. Relying solely on `findById()` before insertion leaves a race window where two threads observe `existing == null` and attempt concurrent `INSERT` operations.

### Solution (Database Constraint & Exception Safety)
1. **Database Schema**: Unique constraint `uk_machine_events_event_id` enforced on column `event_id`.
2. **Transaction Handling**: Batch ingestion handles `DataIntegrityViolationException` / `EntityExistsException` gracefully, recovering atomically to fetch the existing row and apply update/dedup logic without failing the batch request with a 500 error.

---

## 3. Technology Stack & Database Strategy

- **Spring Boot 3.4.3**: Adopted as the current stable General Availability release for Java 17 enterprise applications.
- **PostgreSQL + Flyway (Production / Docker)**: Schema migrations managed via Flyway (`db/migration/V1__init_schema.sql`).
- **H2 In-Memory Fallback (Local Dev & Unit Testing)**: Enables instant local test execution (`application-test.yml`) when Docker/PostgreSQL is unavailable.
- **Observability**: Spring Boot Actuator with Micrometer Prometheus metrics (`/actuator/prometheus`) exposing custom counters:
  - `factory.events.received`
  - `factory.events.duplicates`
  - `factory.events.updated`