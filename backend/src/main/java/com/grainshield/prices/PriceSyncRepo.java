package com.grainshield.prices;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface PriceSyncRepo extends JpaRepository<PriceSync,Long>{Optional<PriceSync> findFirstByOrderByStartedAtDesc();}
