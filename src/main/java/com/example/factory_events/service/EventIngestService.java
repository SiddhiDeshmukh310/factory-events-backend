package com.example.factory_events.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.factory_events.dto.EventRequest;
import com.example.factory_events.model.MachineEvent;
import com.example.factory_events.repository.MachineEventRepository;

@Service
public class EventIngestService {

    private final MachineEventRepository repo;

    public EventIngestService(MachineEventRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public int ingest(List<EventRequest> events) {

        int accepted = 0;

        for (EventRequest req : events) {

            // 1️⃣ Validation
            if (req.durationMs < 0 || req.durationMs > 6 * 60 * 60 * 1000) {
                continue;
            }

            if (req.eventTime.isAfter(Instant.now().plusSeconds(15 * 60))) {
                continue;
            }

            String payloadHash = generateHash(req);

            MachineEvent existing = repo.findById(req.eventId).orElse(null);

            // 2️⃣ Dedup / update logic
            if (existing != null) {
                if (existing.getPayloadHash().equals(payloadHash)) {
                    continue; // dedupe
                }
                if (existing.getReceivedTime().isAfter(Instant.now())) {
                    continue; // older update ignored
                }
            }

            // 3️⃣ Save / update
            MachineEvent e = new MachineEvent();
            e.setEventId(req.eventId);
            e.setMachineId(req.machineId);
            e.setFactoryId(req.factoryId);
            e.setLineId(req.lineId);
            e.setEventTime(req.eventTime);
            e.setReceivedTime(Instant.now());
            e.setDurationMs(req.durationMs);
            e.setDefectCount(req.defectCount);
            e.setPayloadHash(payloadHash);

            repo.save(e);
            accepted++;
        }

        return accepted;
    }

    private String generateHash(EventRequest r) {
        return (r.eventId + "|" + r.machineId + "|" + r.durationMs + "|" + r.defectCount).hashCode() + "";
    }
}
