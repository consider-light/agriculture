package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface ReadingRepo extends JpaRepository<Reading,Long> {
Optional<Reading> findFirstByRoomIdOrderByRecordedAtDescIdDesc(Long roomId);
}
