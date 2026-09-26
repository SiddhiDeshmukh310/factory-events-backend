package com.example.factory_events.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.factory_events.dto.EventRequest;
import com.example.factory_events.dto.EventResponse;
import com.example.factory_events.model.MachineEvent;
import com.example.factory_events.repository.MachineEventRepository;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

@Service
public class EventIngestService {

    private final MachineEventRepository repo;
    private final Counter eventsReceivedCounter;
    private final Counter eventsDuplicatesCounter;
    private final Counter eventsUpdatedCounter;

    public EventIngestService(MachineEventRepository repo, MeterRegistry registry) {
        this.repo = repo;
        this.eventsReceivedCounter = registry.counter("factory.events.received");
        this.eventsDuplicatesCounter = registry.counter("factory.events.duplicates");
        this.eventsUpdatedCounter = registry.counter("factory.events.updated");
    }

    @Transactional
    public EventResponse ingest(List<EventRequest> events) {
        int accepted = 0;
        int duplicates = 0;
        int updated = 0;

        if (events == null || events.isEmpty()) {
            return new EventResponse(0, 0, 0, 0);
        }

        for (EventRequest req : events) {
            eventsReceivedCounter.increment();

            // 1. Validation Checks
            if (req.getDurationMs() < 0 || req.getDurationMs() > 6 * 60 * 60 * 1000L) {
                continue;
            }

            if (req.getEventTime().isAfter(Instant.now().plusSeconds(15 * 60))) {
                continue;
            }

            String payloadHash = generateSha256Hash(req);

            // Synchronize per eventId to prevent concurrent check-then-insert race conditions within JVM
            synchronized (req.getEventId().intern()) {
                MachineEvent existing = repo.findById(req.getEventId()).orElse(null);

                if (existing != null) {
                    // Deduplication check
                    if (existing.getPayloadHash().equals(payloadHash)) {
                        duplicates++;
                        eventsDuplicatesCounter.increment();
                        continue;
                    }

                    // Stale update check: strictly older machine event time is rejected
                    if (req.getEventTime().isBefore(existing.getEventTime())) {
                        duplicates++;
                        eventsDuplicatesCounter.increment();
                        continue;
                    }

                    // Equal or newer eventTime with updated payload -> update record
                    existing.setMachineId(req.getMachineId());
                    existing.setFactoryId(req.getFactoryId());
                    existing.setLineId(req.getLineId());
                    existing.setEventTime(req.getEventTime());
                    existing.setReceivedTime(Instant.now());
                    existing.setDurationMs(req.getDurationMs());
                    existing.setDefectCount(req.getDefectCount());
                    existing.setPayloadHash(payloadHash);

                    repo.save(existing);
                    updated++;
                    eventsUpdatedCounter.increment();
                    accepted++;
                    continue;
                }

                // New Event Insertion
                MachineEvent newEvent = new MachineEvent();
                newEvent.setEventId(req.getEventId());
                newEvent.setMachineId(req.getMachineId());
                newEvent.setFactoryId(req.getFactoryId());
                newEvent.setLineId(req.getLineId());
                newEvent.setEventTime(req.getEventTime());
                newEvent.setReceivedTime(Instant.now());
                newEvent.setDurationMs(req.getDurationMs());
                newEvent.setDefectCount(req.getDefectCount());
                newEvent.setPayloadHash(payloadHash);

                try {
                    repo.saveAndFlush(newEvent);
                    accepted++;
                } catch (DataIntegrityViolationException ex) {
                    // Database unique constraint fallback
                    MachineEvent concurrentExisting = repo.findById(req.getEventId()).orElse(null);
                    if (concurrentExisting != null) {
                        if (concurrentExisting.getPayloadHash().equals(payloadHash)) {
                            duplicates++;
                            eventsDuplicatesCounter.increment();
                        } else if (!req.getEventTime().isBefore(concurrentExisting.getEventTime())) {
                            concurrentExisting.setMachineId(req.getMachineId());
                            concurrentExisting.setFactoryId(req.getFactoryId());
                            concurrentExisting.setLineId(req.getLineId());
                            concurrentExisting.setEventTime(req.getEventTime());
                            concurrentExisting.setReceivedTime(Instant.now());
                            concurrentExisting.setDurationMs(req.getDurationMs());
                            concurrentExisting.setDefectCount(req.getDefectCount());
                            concurrentExisting.setPayloadHash(payloadHash);

                            repo.save(concurrentExisting);
                            updated++;
                            eventsUpdatedCounter.increment();
                            accepted++;
                        }
                    }
                }
            }
        }

        return new EventResponse(accepted, events.size(), duplicates, updated);
    }

    public static String generateSha256Hash(EventRequest r) {
        String raw = r.getEventId() + "|" + r.getMachineId() + "|" + r.getDurationMs() + "|" + r.getDefectCount();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not found", e);
        }
    }
}