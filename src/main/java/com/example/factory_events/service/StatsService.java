package com.example.factory_events.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.factory_events.dto.StatsResult;
import com.example.factory_events.model.MachineEvent;
import com.example.factory_events.repository.MachineEventRepository;

@Service
public class StatsService {

    private final MachineEventRepository repo;

    public StatsService(MachineEventRepository repo) {
        this.repo = repo;
    }

    public StatsResult getStats(String machineId, Instant start, Instant end) {
        if (start.isAfter(end) || start.equals(end)) {
            throw new IllegalArgumentException("Start time must be before end time");
        }

        List<MachineEvent> events =
                repo.findByMachineIdAndEventTimeGreaterThanEqualAndEventTimeLessThan(
                        machineId, start, end
                );

        long eventsCount = events.size();

        long defectsCount = events.stream()
                .filter(e -> e.getDefectCount() >= 0)
                .mapToLong(MachineEvent::getDefectCount)
                .sum();

        double windowHours = Duration.between(start, end).toSeconds() / 3600.0;
        double avgDefectRate = windowHours == 0 ? 0 : defectsCount / windowHours;
        String status = avgDefectRate < 2.0 ? "Healthy" : "Warning";

        return new StatsResult(
                machineId,
                start,
                end,
                eventsCount,
                defectsCount,
                avgDefectRate,
                status
        );
    }
}