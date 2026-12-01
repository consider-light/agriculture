package com.grainshield.transport;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.*;
public interface RoadGeometryRepo extends JpaRepository<RoadGeometry,Long>{Optional<RoadGeometry> findByCode(String code);}
