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
import com.example.factory_events.dto.StatsResult;
import com.example.factory_events.repository.MachineEventRepository;
import com.example.factory_events.service.EventIngestService;
import com.example.factory_events.service.StatsService;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class StatsServiceTest {

    @Autowired
    private EventIngestService ingestService;

    @Autowired
    private StatsService statsService;

    @Autowired
    private MachineEventRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("Stats calculation includes valid events and excludes defectCount = -1 sentinel values")
    void testStatsCalculationWithSentinelValues() {
        Instant t1 = Instant.parse("2026-01-15T10:00:00Z");
        Instant t2 = Instant.parse("2026-01-15T11:00:00Z");
        Instant start = Instant.parse("2026-01-15T00:00:00Z");
        Instant end = Instant.parse("2026-01-15T23:59:59Z");

        // Ingest 3 events: 2 with defects (2 + 3 = 5), 1 with sentinel defectCount = -1 (unknown)
        EventRequest e1 = new EventRequest("S-1", t1, "M-STATS", "F-1", "L-1", 1000L, 2);
        EventRequest e2 = new EventRequest("S-2", t2, "M-STATS", "F-1", "L-1", 1000L, 3);
        EventRequest e3 = new EventRequest("S-3", t1, "M-STATS", "F-1", "L-1", 1000L, -1);

        ingestService.ingest(List.of(e1, e2, e3));

        StatsResult stats = statsService.getStats("M-STATS", start, end);

        assertThat(stats.getEventsCount()).isEqualTo(3);
        assertThat(stats.getDefectsCount()).isEqualTo(5); // 2 + 3 = 5 (-1 excluded)
        assertThat(stats.getStatus()).isNotNull();
    }
}