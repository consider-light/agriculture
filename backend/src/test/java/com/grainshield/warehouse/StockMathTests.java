package com.grainshield.warehouse;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class StockMathTests {
 private BigDecimal n(String s){return new BigDecimal(s);}
 @Test @DisplayName("WB01 数量合法性与精度边界") void quantity(){
  assertThrows(IllegalArgumentException.class,()->StockMath.positive(null));
  for(String s:List.of("0","-1","0.001","1000000000"))assertThrows(IllegalArgumentException.class,()->StockMath.positive(n(s)));
  assertEquals(n("0.01"),StockMath.positive(n("0.01")));assertEquals(n("999999999.99"),StockMath.positive(n("999999999.99")));
 }
 @Test @DisplayName("WB02 入库库容边界") void capacity(){
  assertEquals(n("10.00"),StockMath.afterIn(n("0"),n("0"),n("10"),n("10")));
  assertThrows(IllegalArgumentException.class,()->StockMath.afterIn(n("10"),n("10"),n("0.01"),n("10")));
 }
 @Test @DisplayName("WB03 出库余额与不足分支") void issue(){
  assertEquals(n("0.00"),StockMath.afterOut(n("10"),n("10")));
  assertEquals(n("0.01"),StockMath.afterOut(n("10"),n("9.99")));
  assertThrows(IllegalArgumentException.class,()->StockMath.afterOut(n("10"),n("10.01")));
 }
 @Test @DisplayName("WB04 最低库存等于阈值解除") void threshold(){
  assertTrue(StockMath.low(n("9.99"),n("10")));assertFalse(StockMath.low(n("10"),n("10")));assertFalse(StockMath.low(n("10.01"),n("10")));
 }
 @Test @DisplayName("WB05 批次库龄日期边界") void age(){
  LocalDate d=LocalDate.of(2026,11,30);assertEquals(0,StockMath.age(d,d));assertEquals(1,StockMath.age(d.minusDays(1),d));
  assertThrows(IllegalArgumentException.class,()->StockMath.age(null,d));assertThrows(IllegalArgumentException.class,()->StockMath.age(d.plusDays(1),d));
 }
 @Test @DisplayName("WB06 温湿度各条件与组合分支") void condition(){
  assertEquals(List.of(),StockMath.environment(n("30"),n("75"),n("30"),n("75")));
  assertEquals(List.of("TEMPERATURE"),StockMath.environment(n("30.01"),n("75"),n("30"),n("75")));
  assertEquals(List.of("HUMIDITY"),StockMath.environment(n("30"),n("75.01"),n("30"),n("75")));
  assertEquals(List.of("TEMPERATURE","HUMIDITY"),StockMath.environment(n("31"),n("76"),n("30"),n("75")));
 }
}

