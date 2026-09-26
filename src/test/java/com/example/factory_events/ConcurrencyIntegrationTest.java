package com.example.factory_events;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.example.factory_events.dto.EventRequest;
import com.example.factory_events.model.MachineEvent;
import com.example.factory_events.repository.MachineEventRepository;
import com.example.factory_events.service.EventIngestService;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyIntegrationTest {

    @Autowired
    private EventIngestService service;

    @Autowired
    private MachineEventRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    /**
     * CONCURRENCY & IDEMPOTENCY TEST:
     * 50 concurrent threads submit identical eventId simultaneously.
     * Database unique constraint & DataIntegrityViolationException handling guarantee:
     * 1. Exactly 1 row exists in database afterward.
     * 2. 0 uncaught exceptions or 500 server errors occur.
     */
    @Test
    @DisplayName("50 concurrent threads submitting identical eventId simultaneously produce exactly 1 database row without exceptions")
    void test50ConcurrentThreadsIngestingIdenticalEventId() throws InterruptedException {
        int threadCount = 50;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(threadCount);

        AtomicInteger totalAcceptedCount = new AtomicInteger(0);
        AtomicInteger exceptionCount = new AtomicInteger(0);

        Instant eventTime = Instant.now();

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await(); // Wait for sync start signal
                    EventRequest req = new EventRequest("EVT-CONCURRENCY-1", eventTime, "M-CONCURRENCY", "F-1", "L-1", 1200L, 0);
                    var resp = service.ingest(List.of(req));
                    totalAcceptedCount.addAndGet(resp.getAccepted());
                } catch (Exception e) {
                    exceptionCount.incrementAndGet();
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        readyLatch.await();
        startLatch.countDown(); // Release all 50 threads at exact same instant
        finishLatch.await();
        executor.shutdown();

        // 1. Assert ZERO uncaught exceptions or 500 crashes occurred across all 50 threads
        assertThat(exceptionCount.get()).isEqualTo(0);

        // 2. Assert EXACTLY 1 row exists in the database
        assertThat(repository.count()).isEqualTo(1);

        // 3. Assert saved database row contains expected data
        MachineEvent saved = repository.findById("EVT-CONCURRENCY-1").orElseThrow();
        assertThat(saved.getMachineId()).isEqualTo("M-CONCURRENCY");
    }
}