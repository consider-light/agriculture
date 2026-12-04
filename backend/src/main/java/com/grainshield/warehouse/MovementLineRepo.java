package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface MovementLineRepo extends JpaRepository<MovementLine,Long> {
List<MovementLine> findByMovementIdOrderByIdAsc(Long movementId);
@Query("select count(l) > 0 from WarehouseMovementLine l where l.batch.id = :batchId and l.movement.id > :movementId")
boolean hasLaterUsage(@Param("batchId") Long batchId,@Param("movementId") Long movementId);
}
