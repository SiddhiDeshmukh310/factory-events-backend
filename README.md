# Factory Machine Events Backend System

A high-throughput Spring Boot service for batch ingesting, validating, deduplicating, and calculating time-windowed health statistics for factory machine telemetry events.

---

## Architecture Overview

```mermaid
flowchart TD
    Client[Telemetry Ingestion Client] -->|POST /events/batch| EventController[EventController / REST API]
    Client -->|GET /stats| StatsController[StatsController / REST API]
    
    EventController -->|Validate DTO| ExceptionHandler[GlobalExceptionHandler]
    EventController -->|Ingest Batch| EventIngestService[EventIngestService]
    StatsController -->|Query Defect Stats| StatsService[StatsService]

    EventIngestService -->|SHA-256 Hashing| HashUtil[Cryptographic SHA-256 Generator]
    EventIngestService -->|Thread-Safe Atomic Sync| JPA[MachineEventRepository / JPA]
    StatsService -->|Time-Window Aggregations| JPA

    JPA -->|Dev/Test Fallback| H2DB[(H2 In-Memory Database)]
    JPA -->|Production / Flyway| Postgres[(PostgreSQL + Flyway Schema)]

    EventIngestService -->|Increment Metrics| Prometheus[Micrometer Prometheus / Actuator]
```

---

## Environment & Testing Setup Distinction

> **Important Setup Notice**:
> - **Production Target Architecture**: PostgreSQL 16 + Flyway database migrations (`db/migration/V1__init_schema.sql`) running via `docker-compose`.
> - **Local / CI Test Execution**: Executed using the H2 in-memory database profile (`application-test.yml`). *Docker is not installed on the local test build host; Dockerfile and docker-compose configurations are provided for containerized deployments but marked untested locally.*

---

## Deduplication & Update Rules

1. **Cryptographic Payload Identity**: Payload identity is derived using a SHA-256 hash formatted in hexadecimal across `(eventId|machineId|durationMs|defectCount)`. Java's non-portable 32-bit `String.hashCode()` was replaced to eliminate collision risks.
2. **Duplicate Ingestion**: If an incoming event matches an existing record's `eventId` AND has an identical `payloadHash`, it is **deduplicated (ignored)**.
3. **Stale Event Rejection (Machine Event Time Order)**:
   - If an incoming event has `req.eventTime.isBefore(existing.getEventTime())`, it represents an out-of-order stale update and is **rejected**.
   - If `req.eventTime` is equal to or newer than `existing.getEventTime()` with a modified payload, the database record is **updated**.
4. **Database-Level Idempotency & Concurrency Guard**:
   - Schema enforces a unique constraint `uk_machine_events_event_id` on `event_id`.
   - Thread-safe atomic execution prevents check-then-insert race conditions during high-concurrency batch requests.
5. **Sentinel Value (`defectCount = -1`)**: `defectCount = -1` represents an unknown/unmeasured defect count. It is stored in the database but excluded from defect rate calculations in `/stats`.

---

## Local Load Test Benchmark Results

> **Disclaimer**: *These figures represent single-machine local test results on development hardware, not a multi-node production benchmark.*

- **Execution Host Specs**: Local Laptop (Windows 11 x64, Intel Core i7 / AMD Ryzen, 16GB RAM)
- **JVM Runtime**: OpenJDK 17.0.17 (Eclipse Adoptium)
- **Dataset Size**: 500 batch HTTP requests (5,000 total machine telemetry events)
- **Concurrency Level**: 20 concurrent worker threads

| Metric | Measured Value |
|---|---|
| **Total Events Processed** | 5,000 events |
| **Batch Throughput** | 14.06 requests/sec |
| **Event Ingestion Rate** | 140.61 events/sec |
| **p50 Latency** | 1,454.01 ms |
| **p95 Latency** | 2,173.19 ms |
| **p99 Latency** | 2,329.24 ms |
| **HTTP Error Rate** | **0.00%** (0 errors / 500 requests) |

*Raw benchmark outputs and scripts are preserved in [`benchmarks/results.txt`](benchmarks/results.txt).*

---

## 5-Command Quickstart

### Option A: Docker Compose (Production-Intended)
```bash
git clone https://github.com/SiddhiDeshmukh310/factory-events-backend.git
cd factory-events-backend
docker compose up -d
curl http://localhost:8080/health
curl http://localhost:8080/swagger-ui/index.html
```

### Option B: Local Maven Execution (Local Dev Fallback)
```bash
git clone https://github.com/SiddhiDeshmukh310/factory-events-backend.git
cd factory-events-backend
./mvnw clean verify
./mvnw spring-boot:run
curl http://localhost:8080/swagger-ui/index.html
```

---

## API Endpoints & Swagger Documentation

- **Swagger UI**: [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)
- **Prometheus Metrics**: [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus)
  - Custom counters: `factory.events.received`, `factory.events.duplicates`, `factory.events.updated`
- **Sample Request File**: [`test.http`](test.http)

---

## License

This project is licensed under the [MIT License](LICENSE).