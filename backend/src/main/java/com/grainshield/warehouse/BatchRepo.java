package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface BatchRepo extends JpaRepository<Batch,Long> {
Optional<Batch> findByRoomIdAndGrainIdAndBatchNo(Long roomId,Long grainId,String batchNo); List<Batch> findByRoomIdAndGrainIdOrderByReceivedOnAscIdAsc(Long roomId,Long grainId);
}
