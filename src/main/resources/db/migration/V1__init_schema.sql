CREATE TABLE IF NOT EXISTS machine_events (
    event_id VARCHAR(255) NOT NULL PRIMARY KEY,
    machine_id VARCHAR(255) NOT NULL,
    factory_id VARCHAR(255),
    line_id VARCHAR(255),
    event_time TIMESTAMP WITH TIME ZONE NOT NULL,
    received_time TIMESTAMP WITH TIME ZONE NOT NULL,
    duration_ms BIGINT NOT NULL,
    defect_count INT NOT NULL,
    payload_hash VARCHAR(255) NOT NULL,
    CONSTRAINT uk_machine_events_event_id UNIQUE (event_id)
);

CREATE INDEX IF NOT EXISTS idx_machine_events_machine_time 
ON machine_events (machine_id, event_time);