package com.grainshield.prices;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class PriceSourceTests {
 ObjectMapper json=new ObjectMapper();
 String fixture(String name)throws Exception{return new String(getClass().getResourceAsStream("/prices/"+name).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}
 @Test void actualPfscCatalogAndQuotes()throws Exception{
  Map<String,PriceSources.Market> markets=new HashMap<>();PriceSources.walkMarkets(json.readTree(fixture("regions.json")),null,null,markets);
  assertTrue(markets.size()>300);
  for(String id:List.of("1444","9","6")){
   var spec=PriceSources.PFSC_SPECS.stream().filter(s->s.id().equals(id)).findFirst().orElseThrow();
   var data=json.readTree(fixture("quote-"+id+".json")).get("decoded");
   var rows=PriceSources.parsePfsc(spec,data,markets);assertFalse(rows.isEmpty());assertTrue(rows.stream().allMatch(q->q.price.signum()>0));
   assertTrue(rows.stream().anyMatch(q->q.provinceCode!=null));assertTrue(rows.stream().allMatch(q->q.grainCode.equals(spec.grain())));
  }
 }
 @Test void actualNbsAnnouncementsAndUnit()throws Exception{
  for(int i=0;i<6;i++){
   var rows=PriceSources.parseNbs(fixture("nbs-"+i+".html"),PriceSources.NBS_BOOTSTRAP.get(i));assertEquals(3,rows.size());
   assertTrue(rows.stream().allMatch(q->q.originalPrice.divide(java.math.BigDecimal.valueOf(1000)).compareTo(q.price)==0));
   assertTrue(rows.stream().allMatch(q->q.provinceCode==null&&q.frequency.equals("TEN_DAY")));
  }
 }
 @Test void malformedAndFutureRejected()throws Exception{
  var spec=PriceSources.PFSC_SPECS.getFirst();
  assertThrows(IllegalArgumentException.class,()->PriceSources.parsePfsc(spec,json.readTree("{\"date\":\"2026-01-01\",\"x\":[\"M\"],\"y\":[]}"),Map.of()));
  assertThrows(IllegalArgumentException.class,()->PriceSources.parsePfsc(spec,json.readTree("{\"date\":\"2099-01-01\",\"x\":[],\"y\":[]}"),Map.of()));
  assertThrows(IllegalArgumentException.class,()->PriceSources.parsePfsc(spec,json.readTree("{\"date\":\"2026-01-01\",\"x\":[\"M\",\"M\"],\"y\":[1,2]}"),Map.of()));
 }
 @Test void unknownRegionNotInventedAndZeroExcluded()throws Exception{
  var rows=PriceSources.parsePfsc(PriceSources.PFSC_SPECS.getFirst(),json.readTree("{\"date\":\"2026-01-01\",\"x\":[\"unknown\",\"zero\"],\"y\":[2,0]}"),Map.of());
  assertEquals(1,rows.size());assertNull(rows.getFirst().provinceCode);
 }
 @Test void publicEncryptedActualResponseDecoded()throws Exception{
  String script=fixture("app.js");String home="<script src=\"js/app.test.js\"></script>";
  var sources=new PriceSources(json){@Override protected String download(String url,boolean post){return url.endsWith(".js")?script:home;}};
  var q=json.readTree(fixture("quote-6.json"));assertEquals(q.get("decoded"),sources.decode(q.path("response").get("data")));
 }
}
