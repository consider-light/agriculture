package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface TransferRepo extends JpaRepository<Transfer,Long> {
Optional<Transfer> findByRequestKey(String requestKey);
}
