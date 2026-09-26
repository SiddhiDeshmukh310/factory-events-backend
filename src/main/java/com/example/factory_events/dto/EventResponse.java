package com.example.factory_events.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventResponse {
    private int accepted;
    private int received;
    private int duplicates;
    private int updated;
}