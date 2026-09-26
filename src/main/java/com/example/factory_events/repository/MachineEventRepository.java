package com.example.factory_events.repository;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.example.factory_events.model.MachineEvent;

@Repository
public interface MachineEventRepository extends JpaRepository<MachineEvent, String> {

    List<MachineEvent> findByMachineIdAndEventTimeGreaterThanEqualAndEventTimeLessThan(
            String machineId,
            Instant start,
            Instant end
    );
}