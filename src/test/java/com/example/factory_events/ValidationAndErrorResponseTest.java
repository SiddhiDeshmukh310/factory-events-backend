package com.example.factory_events;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ValidationAndErrorResponseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Invalid DTO fields (negative duration) return HTTP 400 Bad Request with structured error JSON")
    void testInvalidFieldsReturn400() throws Exception {
        var invalidReq = new com.example.factory_events.dto.EventRequest(
                "", // blank eventId
                Instant.now(),
                "M-1",
                "F-1",
                "L-1",
                -500L, // negative duration
                0
        );

        mockMvc.perform(post("/events/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(List.of(invalidReq))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    @DisplayName("Invalid stats query parameters (start after end) return HTTP 400 Bad Request")
    void testInvalidStatsWindowReturn400() throws Exception {
        Instant start = Instant.parse("2026-01-15T12:00:00Z");
        Instant end = Instant.parse("2026-01-15T10:00:00Z"); // end before start

        mockMvc.perform(get("/stats")
                .param("machineId", "M-1")
                .param("start", start.toString())
                .param("end", end.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}