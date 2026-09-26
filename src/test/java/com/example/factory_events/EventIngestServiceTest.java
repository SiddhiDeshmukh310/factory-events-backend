package com.example.factory_events;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.example.factory_events.dto.EventRequest;
import com.example.factory_events.dto.EventResponse;
import com.example.factory_events.model.MachineEvent;
import com.example.factory_events.repository.MachineEventRepository;
import com.example.factory_events.service.EventIngestService;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class EventIngestServiceTest {

    @Autowired
    private EventIngestService service;

    @Autowired
    private MachineEventRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("Valid event is accepted and persisted in database")
    void testValidEventAccepted() {
        EventRequest req = new EventRequest("E-1", Instant.now(), "M-1", "F-1", "L-1", 1000L, 0);
        EventResponse resp = service.ingest(List.of(req));

        assertThat(resp.getAccepted()).isEqualTo(1);
        assertThat(resp.getDuplicates()).isEqualTo(0);
        assertThat(repository.findById("E-1")).isPresent();
    }

    /**
     * STALE UPDATE BUG TEST & PROOF:
     * 
     * OLD BUGGY CODE:
     *   if (existing.getReceivedTime().isAfter(Instant.now())) { continue; }
     * 
     * WHY THE OLD CODE FAILED:
     *   `existing.getReceivedTime()` is set in the past when the record was created.
     *   `(past_time).isAfter(Instant.now())` is ALWAYS false.
     *   Therefore, an out-of-order event with an OLDER eventTime arriving AFTER a NEWER event
     *   was INCORRECTLY processed and OVERWROTE the newer event in the database!
     * 
     * FIXED CODE:
     *   if (req.getEventTime().isBefore(existing.getEventTime())) { continue; }
     * 
     * PROOF:
     *   When event with T2 (newer) arrives first, then event with T1 (older) arrives second:
     *   The T1 event is REJECTED as a stale update, preserving T2 in the database.
     */
    @Test
    @DisplayName("Out-of-order delivery: event with older eventTime arriving AFTER newer eventTime is REJECTED")
    void testOutOfOrderStaleUpdateRejected() {
        Instant newerTime = Instant.parse("2026-01-15T10:10:00Z");
        Instant olderTime = Instant.parse("2026-01-15T10:00:00Z");

        // 1. Newer event arrives first (T2 = 10:10:00)
        EventRequest newerReq = new EventRequest("E-OUT-OF-ORDER", newerTime, "M-1", "F-1", "L-1", 1000L, 5);
        service.ingest(List.of(newerReq));

        // 2. Older event arrives second out-of-order (T1 = 10:00:00)
        EventRequest olderReq = new EventRequest("E-OUT-OF-ORDER", olderTime, "M-1", "F-1", "L-1", 1000L, 2);
        EventResponse resp = service.ingest(List.of(olderReq));

        // Assert older out-of-order event was rejected as duplicate/stale
        assertThat(resp.getAccepted()).isEqualTo(0);
        assertThat(resp.getDuplicates()).isEqualTo(1);

        // Assert database record still holds newer event's data (defectCount = 5, eventTime = newerTime)
        MachineEvent saved = repository.findById("E-OUT-OF-ORDER").orElseThrow();
        assertThat(saved.getEventTime()).isEqualTo(newerTime);
        assertThat(saved.getDefectCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("Same eventTime with updated payload (e.g. corrected defectCount) proceeds to update")
    void testSameEventTimeUpdatedPayloadSucceeds() {
        Instant eventTime = Instant.parse("2026-01-15T10:00:00Z");

        // 1. Initial event with defectCount = -1 (unknown)
        EventRequest initialReq = new EventRequest("E-CORRECTION", eventTime, "M-1", "F-1", "L-1", 1000L, -1);
        service.ingest(List.of(initialReq));

        // 2. Correction event with SAME eventTime but corrected defectCount = 3
        EventRequest correctedReq = new EventRequest("E-CORRECTION", eventTime, "M-1", "F-1", "L-1", 1000L, 3);
        EventResponse resp = service.ingest(List.of(correctedReq));

        assertThat(resp.getAccepted()).isEqualTo(1);
        assertThat(resp.getUpdated()).isEqualTo(1);

        MachineEvent saved = repository.findById("E-CORRECTION").orElseThrow();
        assertThat(saved.getDefectCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("SHA-256 payload hash is consistent across identical calls")
    void testSha256PayloadHashConsistency() {
        EventRequest req1 = new EventRequest("E-HASH", Instant.now(), "M-1", "F-1", "L-1", 1000L, 0);
        EventRequest req2 = new EventRequest("E-HASH", Instant.now(), "M-1", "F-1", "L-1", 1000L, 0);

        String hash1 = EventIngestService.generateSha256Hash(req1);
        String hash2 = EventIngestService.generateSha256Hash(req2);

        assertThat(hash1).isNotNull();
        assertThat(hash1).hasSize(64); // SHA-256 hex length
        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    @DisplayName("Events violating validation bounds (duration > 6 hours or future eventTime) are rejected")
    void testValidationBoundsRejected() {
        // Duration > 6 hours (21600000 ms)
        EventRequest invalidDuration = new EventRequest("E-BAD-1", Instant.now(), "M-1", "F-1", "L-1", 22000000L, 0);
        // Event time > 15 mins in future
        EventRequest futureTime = new EventRequest("E-BAD-2", Instant.now().plusSeconds(30 * 60), "M-1", "F-1", "L-1", 1000L, 0);

        EventResponse resp = service.ingest(List.of(invalidDuration, futureTime));
        assertThat(resp.getAccepted()).isEqualTo(0);
    }
}