package com.example.factory_events.dto;

import java.time.Instant;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventRequest {

    @NotBlank(message = "eventId is required")
    private String eventId;

    @NotNull(message = "eventTime is required")
    private Instant eventTime;

    @NotBlank(message = "machineId is required")
    private String machineId;

    private String factoryId;
    private String lineId;

    @Min(value = 0, message = "durationMs cannot be negative")
    @Max(value = 21600000, message = "durationMs cannot exceed 6 hours (21600000 ms)")
    private long durationMs;

    @Min(value = -1, message = "defectCount cannot be less than -1")
    private int defectCount;
}