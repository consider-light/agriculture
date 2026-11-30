package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface BalanceRepo extends JpaRepository<Balance,Long> {
Optional<Balance> findByRoomIdAndGrainId(Long roomId,Long grainId); List<Balance> findByRoomId(Long roomId);
}
