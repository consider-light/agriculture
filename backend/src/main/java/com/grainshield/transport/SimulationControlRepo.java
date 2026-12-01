package com.grainshield.transport;
import org.springframework.data.jpa.repository.*;import jakarta.persistence.LockModeType;import java.util.*;
public interface SimulationControlRepo extends JpaRepository<SimulationControl,String>{
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select s from SimulationControl s where s.id='WUHAN'") Optional<SimulationControl> locked();
}