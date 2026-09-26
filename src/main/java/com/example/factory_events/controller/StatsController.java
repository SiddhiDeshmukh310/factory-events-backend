package com.example.factory_events.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.factory_events.dto.StatsResult;
import com.example.factory_events.service.StatsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/stats")
@Tag(name = "Machine Statistics", description = "Endpoints for computing time-windowed machine health statistics")
public class StatsController {

    private final StatsService service;

    public StatsController(StatsService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Get Time-Windowed Machine Defect Statistics", description = "Calculates total events, defects, average defect rate per hour, and health status")
    public ResponseEntity<StatsResult> getStats(
            @RequestParam String machineId,
            @RequestParam Instant start,
            @RequestParam Instant end) {

        StatsResult result = service.getStats(machineId, start, end);
        return ResponseEntity.ok(result);
    }
}