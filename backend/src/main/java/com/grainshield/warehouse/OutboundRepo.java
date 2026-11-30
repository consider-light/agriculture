package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface OutboundRepo extends JpaRepository<Outbound,Long> {
Optional<Outbound> findByRequestKey(String requestKey);
@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select o from WarehouseOutbound o where o.id=:id") Optional<Outbound> locked(@Param("id") Long id);
}
