package com.example.factory_events;

import com.example.factory_events.dto.EventRequest;
import com.example.factory_events.service.EventIngestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class EventIngestTest {

    @Autowired
    EventIngestService service;

    @Test
    void ingest_valid_event_is_accepted() {
        EventRequest e = new EventRequest();
        e.eventId = "T-1";
        e.machineId = "M-TEST";
        e.eventTime = Instant.now();
        e.durationMs = 1000;
        e.defectCount = 0;

        int accepted = service.ingest(List.of(e));

        assertThat(accepted).isEqualTo(1);
    }
}
