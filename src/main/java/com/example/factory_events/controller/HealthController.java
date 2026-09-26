package com.example.factory_events.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Health Check", description = "Endpoint for service liveness probe")
public class HealthController {

    @GetMapping("/health")
    @Operation(summary = "Service Liveness Probe")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }
}