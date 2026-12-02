package com.grainshield.prices;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.math.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:prices-tests;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.jpa.hibernate.ddl-auto=create-drop","logging.level.root=WARN","app.prices.enabled=false"})
@AutoConfigureMockMvc
class PriceFlowTests {
 @Autowired PriceService service;@Autowired PriceQuoteRepo quotes;@Autowired PriceSyncRepo runs;@Autowired TransactionTemplate tx;@Autowired MockMvc mvc;@MockBean PriceSources source;
 @BeforeEach void clean(){quotes.deleteAll();runs.deleteAll();service.active.set(false);service.requested=Instant.EPOCH;}
 PriceQuote quote(String value,String provider){var q=PriceSources.quote("RICE",provider,"6","大米","大米",LocalDate.now(),new BigDecimal(value),"元/公斤","https://pfsc.agri.cn/","abc");q.marketKey="M";q.marketName="测试市场";q.frequency=provider.equals("PFSC")?"DAILY":"TEN_DAY";q.periodStart=q.priceDate;q.periodEnd=q.priceDate;PriceSources.finishKey(q);return q;}
 void save(PriceQuote q){tx.executeWithoutResult(s->service.persist(new PriceSources.Batch(List.of(q),List.of(),1),new PriceSync()));}
 @Test void upsertAndCorrectionRevision(){save(quote("3","PFSC"));save(quote("3","PFSC"));assertEquals(1,quotes.count());save(quote("3.1","PFSC"));assertEquals(1,quotes.count());assertEquals(1,quotes.findAll().getFirst().revision);assertEquals(0,new BigDecimal("3.1").compareTo(quotes.findAll().getFirst().price));}
 @Test void failurePreservesHistory(){save(quote("3","PFSC"));when(source.collect(anySet())).thenThrow(new IllegalStateException("offline"));service.sync();assertEquals(1,quotes.count());assertEquals("FAILED",runs.findFirstByOrderByStartedAtDesc().orElseThrow().status);}
 @Test void sourcesStaySeparate(){save(quote("3","PFSC"));save(quote("4","NBS"));var data=service.dashboard("RICE","PFSC",180,"","");var trend=(List<Map<String,Object>>)data.get("trend");assertEquals(0,new BigDecimal("3").compareTo((BigDecimal)trend.getFirst().get("mean")));var nbs=service.dashboard("RICE","NBS",180,"","");assertNull(((Map<?,?>)nbs.get("stats")).get("min"));}
 @Test void permissionsAndValidation()throws Exception{
  mvc.perform(get("/api/prices/dashboard")).andExpect(status().isForbidden());
  mvc.perform(get("/api/prices/dashboard").with(user("node").roles("NODE_MANAGER"))).andExpect(status().isOk());
  mvc.perform(post("/api/prices/sync").with(user("node").roles("NODE_MANAGER"))).andExpect(status().isForbidden());
  mvc.perform(get("/api/prices/dashboard?grain=BAD").with(user("admin").roles("ADMIN"))).andExpect(status().isBadRequest());
  service.active.set(true);mvc.perform(post("/api/prices/sync").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.accepted").value(false));
 }
 @Test void interruptedRunRecoverable(){PriceSync r=new PriceSync();r.status="RUNNING";r.startedAt=Instant.now();runs.save(r);service.ready();assertEquals("INTERRUPTED",runs.findFirstByOrderByStartedAtDesc().orElseThrow().status);}
 @Test void cooldownStopsDuplicateJobs(){service.requested=Instant.now();assertEquals(false,service.requestSync().get("accepted"));verify(source,never()).collect(anySet());}
 @Test void observedSnapshotsImportOnceWithoutOverwritingCorrections(){service.importObservedSnapshots();long count=quotes.count();assertEquals(39,count);assertTrue(quotes.findAll().stream().allMatch(q->"OBSERVED_SNAPSHOT".equals(q.acquisition)));var old=quotes.findAll().getFirst();old.price=new BigDecimal("9.123");quotes.save(old);service.importObservedSnapshots();assertEquals(count,quotes.count());assertEquals(0,new BigDecimal("9.123").compareTo(quotes.findById(old.id).orElseThrow().price));assertEquals(1,((List<?>)service.dashboard("PADDY","AUTO",180,"","").get("markets")).size());}
}
