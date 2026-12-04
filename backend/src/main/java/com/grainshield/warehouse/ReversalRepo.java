package com.grainshield.warehouse;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface ReversalRepo extends JpaRepository<Reversal,Long> {
boolean existsByMovementId(Long movementId);
List<Reversal> findAllByOrderByIdDesc();
}
