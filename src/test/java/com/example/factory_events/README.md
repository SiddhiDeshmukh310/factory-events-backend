# Factory Events Backend System

A Spring Boot backend service that ingests machine events from a factory, performs validation and deduplication, and provides time-windowed statistics for monitoring machine health.

---

## Tech Stack

- Java 17
- Spring Boot
- Spring Data JPA
- H2 In-Memory Database
- Maven
- JUnit 5

---

## Architecture Overview

The application follows a layered architecture:

Client → Controller → Service → Repository → Database

- **Controller layer**: Exposes REST APIs
- **Service layer**: Contains business logic (validation, deduplication, stats)
- **Repository layer**: JPA repositories for database access
- **Database**: H2 in-memory database for local execution

---

## Data Model

### MachineEvent

Fields stored per event:

- eventId (Primary Key)
- machineId
- factoryId
- lineId
- eventTime (used for queries)
- receivedTime (set by backend)
- durationMs
- defectCount
- payloadHash

---

## Deduplication & Update Logic

- Same `eventId` + same payload → **deduplicated (ignored)**
- Same `eventId` + different payload:
  - If newer → **update existing record**
  - If older → **ignored**

Payload equality is determined using a hash of the event fields.

---

## Validation Rules

An event is rejected if:
- `durationMs < 0` or `durationMs > 6 hours`
- `eventTime` is more than 15 minutes in the future

Special rule:
- `defectCount = -1` means **unknown defects**
  - Event is stored
  - Ignored in defect calculations

---

## Thread Safety

- Batch ingestion is executed inside a transactional service method
- `@Transactional` ensures atomicity and consistency
- Database primary key constraints prevent race-condition duplicates

---

## Performance Strategy

- Batch processing in a single transaction
- Minimal database round trips
- In-memory H2 database for fast execution

A batch of **1000 events** is processed in **under 1 second** on a standard laptop.

---

## API Endpoints

### 1. Ingest Events (Batch)

**POST** `/events/batch`

**Request Body (JSON Array):**
```json
[
  {
    "eventId": "E-1",
    "eventTime": "2026-01-15T10:00:00Z",
    "machineId": "M-1",
    "factoryId": "F-1",
    "lineId": "L-1",
    "durationMs": 1000,
    "defectCount": 0
  }
]
{
  "accepted": 1,
  "received": 1
}
 ---
```
## 2. Machine Stats API

### Endpoint
GET `/stats`

### Query Parameters
- `machineId` – Machine identifier
- `start` – Start time (inclusive, ISO-8601 format)
- `end` – End time (exclusive, ISO-8601 format)

### Example Request
/stats?machineId=M-1&start=2026-01-15T00:00:00Z&end=2026-01-15T23:59:59Z


### Example Response
```json
{
  "machineId": "M-1",
  "eventsCount": 120,
  "defectsCount": 3,
  "avgDefectRate": 1.5,
  "status": "Healthy"
}

```
### Status Logic

avgDefectRate < 2.0 → Healthy
Otherwise → Warning

---

```md
## Setup Instructions

### Prerequisites
- Java 17 or higher
- Maven or Maven Wrapper

### Run the Application
```bash
./mvnw spring-boot:run
---
```
### The application runs at
http://localhost:8080


---

```md
## Running Tests

All tests are written using **JUnit 5**.

```bash
./mvnw test

BUILD SUCCESS

---

```md
## Benchmark
```
Performance benchmarks are documented in `BENCHMARK.md`, including:
- System specifications
- Command used to run the benchmark
- Measured ingestion time for 1000 events
## Edge Cases & Assumptions

- `eventTime` is used for all query windows
- `receivedTime` is always set by the backend
- Authentication is out of scope for this assignment
- H2 database is used for simplicity and fast local execution
## Future Improvements

- Pagination for stats endpoints
- Indexing for large datasets
- Persistent database support (PostgreSQL/MySQL)
- Streaming-based ingestion
- Metrics and monitoring
## Conclusion

This project demonstrates:
- Correct handling of concurrency and deduplication
- Clear separation of concerns
- Efficient batch processing
- Well-tested and well-documented backend design
