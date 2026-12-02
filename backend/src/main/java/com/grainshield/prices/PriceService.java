package com.grainshield.prices;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.math.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class PriceService {
 final PriceQuoteRepo quotes; final PriceSyncRepo runs; final PriceSources sources; final TransactionTemplate tx;
 final AtomicBoolean active=new AtomicBoolean();
 volatile Instant requested=Instant.EPOCH;
 @Value("${app.prices.enabled:true}") boolean enabled;
 public PriceService(PriceQuoteRepo q,PriceSyncRepo r,PriceSources s,TransactionTemplate t){quotes=q;runs=r;sources=s;tx=t;}
 @EventListener(ApplicationReadyEvent.class) public void ready(){
  for(PriceSync r:runs.findAll())if("RUNNING".equals(r.status)){r.status="INTERRUPTED";r.finishedAt=Instant.now();r.detail="服务重启，中断批次将重新采集";runs.save(r);}
  if(enabled){importObservedSnapshots();requestSync();}
 }
 void importObservedSnapshots(){
  // Captured during the initial public API audit; preserve the observation date, never relabel as today.
  try(var input=getClass().getResourceAsStream("/prices/observed-snapshots.json")){
   if(input==null)return;
   var json=new com.fasterxml.jackson.databind.ObjectMapper();var root=json.readTree(input);
   Map<String,PriceSources.Market> markets=new HashMap<>();PriceSources.walkMarkets(root.get("regions"),null,null,markets);
   List<PriceQuote> missing=new ArrayList<>();
   for(var snapshot:root.path("snapshots")){
    var spec=PriceSources.PFSC_SPECS.stream().filter(s->s.id().equals(snapshot.path("id").asText())).findFirst().orElseThrow();
    Instant observed=Instant.ofEpochMilli(snapshot.path("response").path("timestamp").asLong());
    for(var q:PriceSources.parsePfsc(spec,snapshot.get("decoded"),markets))if(quotes.findByNaturalKey(q.naturalKey).isEmpty()){q.firstCapturedAt=observed;q.acquisition="OBSERVED_SNAPSHOT";missing.add(q);}
   }
   if(!missing.isEmpty()){
    PriceSync r=new PriceSync();r.startedAt=Instant.now();
    tx.executeWithoutResult(status->persist(new PriceSources.Batch(missing,List.of(),markets.size()),r));
    r.finishedAt=Instant.now();r.detail="导入首次接口实测快照，保留原始报价日期与采集时刻";runs.save(r);
   }
  }catch(Exception e){PriceSync r=new PriceSync();r.startedAt=Instant.now();r.finishedAt=Instant.now();r.status="FAILED";r.detail="初始快照导入失败："+PriceSources.safe(e);runs.save(r);}
 }
 @Scheduled(cron="0 30 11,16 * * *",zone="Asia/Shanghai") public void scheduled(){if(enabled)requestSync();}
 public synchronized Map<String,Object> requestSync(){
  if(active.get()||Duration.between(requested,Instant.now()).getSeconds()<60)return Map.of("accepted",false,"message","采集进行中或刚刚完成，请稍后刷新");
  active.set(true);requested=Instant.now();CompletableFuture.runAsync(()->{try{sync();}finally{active.set(false);}});
  return Map.of("accepted",true,"message","已开始采集官方价格");
 }
 void sync(){
  PriceSync run=new PriceSync();run.startedAt=Instant.now();run.status="RUNNING";runs.save(run);
  try{
   var batch=sources.collect(quotes.knownNbsUrls());
   tx.executeWithoutResult(status->persist(batch,run));
  }catch(Exception e){run.status="FAILED";run.inserted=0;run.updated=0;run.unchanged=0;run.detail="采集失败，保留已有价格："+PriceSources.safe(e);}
  finally{run.finishedAt=Instant.now();runs.save(run);}
 }
 void persist(PriceSources.Batch batch,PriceSync run){
  run.received=batch.quotes().size();
  for(PriceQuote q:batch.quotes()){
   var old=quotes.findByNaturalKey(q.naturalKey);Instant now=Instant.now();
   if(old.isPresent()){
    PriceQuote previous=old.get();q.id=previous.id;q.firstCapturedAt=previous.firstCapturedAt;q.revision=previous.revision;
    if(previous.price.compareTo(q.price)!=0){q.revision++;run.updated++;}else run.unchanged++;
   }else{if(q.firstCapturedAt==null)q.firstCapturedAt=now;run.inserted++;}
   if(q.acquisition==null)q.acquisition="LIVE_API";
   q.lastCapturedAt=now;quotes.save(q);
  }
  run.status=batch.quotes().isEmpty()?"FAILED":batch.issues().isEmpty()?"SUCCESS":"PARTIAL";
  run.detail=String.join("；",batch.issues());if(run.detail.length()>3900)run.detail=run.detail.substring(0,3900);
 }
 static Map<String,Object> stats(List<PriceQuote> rows){
  Map<String,Object> out=new LinkedHashMap<>();out.put("count",rows.size());
  if(rows.isEmpty()){out.put("mean",null);out.put("min",null);out.put("max",null);return out;}
  out.put("mean",rows.stream().map(q->q.price).reduce(BigDecimal.ZERO,BigDecimal::add).divide(BigDecimal.valueOf(rows.size()),4,RoundingMode.HALF_UP));
  boolean market="PFSC".equals(rows.getFirst().provider);
  out.put("min",market?rows.stream().map(q->q.price).min(BigDecimal::compareTo).orElse(null):null);
  out.put("max",market?rows.stream().map(q->q.price).max(BigDecimal::compareTo).orElse(null):null);return out;
 }
 static List<PriceQuote> latest(List<PriceQuote> rows){var date=rows.stream().map(q->q.priceDate).max(LocalDate::compareTo);return date.isEmpty()?List.of():rows.stream().filter(q->q.priceDate.equals(date.get())).toList();}
 public Map<String,Object> dashboard(String grain,String provider,int days,String province,String keyword){
  if(!Set.of("PADDY","WHEAT","CORN","RICE").contains(grain)||!Set.of("AUTO","PFSC","NBS").contains(provider)||days<1||days>730||(!province.isEmpty()&&!province.matches("\\d{6}"))||keyword.length()>100)throw new IllegalArgumentException("价格筛选参数不正确");
  var all=quotes.findAll();var cards=new ArrayList<Map<String,Object>>();
  for(String code:List.of("PADDY","WHEAT","CORN","RICE")){
   var daily=latest(all.stream().filter(q->code.equals(q.grainCode)&&"PFSC".equals(q.provider)).toList());
   var rows=daily.isEmpty()?latest(all.stream().filter(q->code.equals(q.grainCode)&&"NBS".equals(q.provider)).toList()):daily;
   var card=stats(rows);card.put("grain",code);if(!rows.isEmpty()){card.put("quote",rows.getFirst());}cards.add(card);
  }
  var selectedGrain=all.stream().filter(q->grain.equals(q.grainCode)).toList();
  String chosen="AUTO".equals(provider)?("PADDY".equals(grain)||selectedGrain.stream().anyMatch(q->"PFSC".equals(q.provider))?"PFSC":"NBS"):provider;
  var series=selectedGrain.stream().filter(q->chosen.equals(q.provider)).toList();var current=latest(series);
  var filtered=current.stream().filter(q->province.isEmpty()||province.equals(q.provinceCode)).filter(q->q.marketName.contains(keyword)).sorted(Comparator.comparing(q->q.price)).toList();
  var periods=new TreeMap<LocalDate,List<PriceQuote>>();
  LocalDate cutoff=LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(days);
  for(var q:series)if(!q.priceDate.isBefore(cutoff)&&(province.isEmpty()||province.equals(q.provinceCode)))periods.computeIfAbsent(q.priceDate,k->new ArrayList<>()).add(q);
  var trend=new ArrayList<Map<String,Object>>();periods.forEach((date,rs)->{var s=stats(rs);s.put("date",date);s.put("periodStart",rs.getFirst().periodStart);trend.add(s);});
  var regions=new TreeMap<String,List<PriceQuote>>();for(var q:current)if(q.provinceCode!=null)regions.computeIfAbsent(q.provinceCode,k->new ArrayList<>()).add(q);
  var provinces=new ArrayList<Map<String,Object>>();regions.forEach((code,rs)->{var s=stats(rs);s.put("code",code);s.put("name",rs.getFirst().provinceName);provinces.add(s);});
  Map<String,Object> result=new LinkedHashMap<>();result.put("cards",cards);result.put("provider",chosen);result.put("selected",current.isEmpty()?null:current.getFirst());result.put("stats",stats(filtered));result.put("trend",trend);result.put("provinces",provinces);result.put("markets",filtered);result.put("unknownProvinceCount",current.stream().filter(q->q.provinceCode==null&&"PFSC".equals(q.provider)).count());result.put("sync",runs.findFirstByOrderByStartedAtDesc().orElse(null));result.put("running",active.get());return result;
 }
}
