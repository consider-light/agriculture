package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface GrainRepo extends JpaRepository<Grain,Long> {
Optional<Grain> findByCode(String code);
}
