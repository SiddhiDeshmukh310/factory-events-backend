package com.example.factory_events.service;

import java.time.Instant;

public record StatsResult(
        String machineId,
        Instant start,
        Instant end,
        long eventsCount,
        long defectsCount,
        double avgDefectRate,
        String status
) {}
