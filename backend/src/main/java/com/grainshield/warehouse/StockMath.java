package com.grainshield.warehouse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
public final class StockMath {
 private StockMath(){}
 public static BigDecimal positive(BigDecimal q){
  if(q==null || q.signum()<=0)throw new IllegalArgumentException("数量必须大于0");
  if(q.scale()>2 || q.compareTo(new BigDecimal("999999999.99"))>0)throw new IllegalArgumentException("数量最多两位小数，且不能超过999999999.99");
  return q.setScale(2);
 }
 public static BigDecimal afterIn(BigDecimal current,BigDecimal total,BigDecimal q,BigDecimal capacity){
  q=positive(q);if(total.add(q).compareTo(capacity)>0)throw new IllegalArgumentException("超过仓房总库容");
  return current.add(q);
 }
 public static BigDecimal afterOut(BigDecimal current,BigDecimal q){
  q=positive(q);if(current.compareTo(q)<0)throw new IllegalArgumentException("库存不足");
  return current.subtract(q);
 }
 public static boolean low(BigDecimal quantity,BigDecimal minimum){return quantity.compareTo(minimum)<0;}
 public static long age(LocalDate from,LocalDate today){
  if(from==null || from.isAfter(today))throw new IllegalArgumentException("日期无效");
  return ChronoUnit.DAYS.between(from,today);
 }
 public static List<String> environment(BigDecimal temperature,BigDecimal humidity,BigDecimal maxTemperature,BigDecimal maxHumidity){
  List<String> risks=new ArrayList<>();if(temperature.compareTo(maxTemperature)>0)risks.add("TEMPERATURE");
  if(humidity.compareTo(maxHumidity)>0)risks.add("HUMIDITY");return risks;
 }
}
