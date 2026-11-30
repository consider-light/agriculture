package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface RoomRepo extends JpaRepository<Room,Long> {
@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from WarehouseRoom r where r.id=:id") Optional<Room> locked(@Param("id") Long id);
}
