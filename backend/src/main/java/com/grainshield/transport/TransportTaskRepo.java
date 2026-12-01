package com.grainshield.transport;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface TransportTaskRepo extends JpaRepository<TransportTask,Long>{List<TransportTask> findByCurrentRunTrue();Optional<TransportTask> findByCode(String code);}
