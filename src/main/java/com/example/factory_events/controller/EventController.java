package com.example.factory_events.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.factory_events.dto.EventRequest;
import com.example.factory_events.service.EventIngestService;

@RestController
@RequestMapping("/events")
public class EventController {

    private final EventIngestService service;

    public EventController(EventIngestService service) {
        this.service = service;
    }

    @PostMapping("/batch")
    public Map<String, Object> ingest(@RequestBody List<EventRequest> events) {
        int accepted = service.ingest(events);
        return Map.of(
                "accepted", accepted,
                "received", events.size()
        );
    }
}
