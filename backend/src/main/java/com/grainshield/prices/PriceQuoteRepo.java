package com.grainshield.prices;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface PriceQuoteRepo extends JpaRepository<PriceQuote,Long>{
 Optional<PriceQuote> findByNaturalKey(String naturalKey);
 List<PriceQuote> findByGrainCodeOrderByPriceDateAscMarketNameAsc(String grainCode);
 @Query("select distinct p.sourceUrl from PriceQuote p where p.provider='NBS'") Set<String> knownNbsUrls();
}
