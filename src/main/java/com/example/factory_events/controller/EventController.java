package com.example.factory_events.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.factory_events.dto.EventRequest;
import com.example.factory_events.dto.EventResponse;
import com.example.factory_events.service.EventIngestService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/events")
@Tag(name = "Event Ingestion", description = "Endpoints for batch ingesting machine telemetry events")
public class EventController {

    private final EventIngestService service;

    public EventController(EventIngestService service) {
        this.service = service;
    }

    @PostMapping("/batch")
    @Operation(summary = "Batch Ingest Factory Machine Events", description = "Ingests, validates, deduplicates, and updates factory machine events")
    public ResponseEntity<EventResponse> ingest(@Valid @RequestBody List<EventRequest> events) {
        EventResponse response = service.ingest(events);
        return ResponseEntity.ok(response);
    }
}