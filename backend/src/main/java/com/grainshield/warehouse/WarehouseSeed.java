package com.grainshield.warehouse;
import com.grainshield.entity.SupplyNode;
import com.grainshield.repository.SupplyNodeRepository;
import com.grainshield.enums.NodeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
@Component @RequiredArgsConstructor
public class WarehouseSeed {
 private final RoomRepo rooms; private final GrainRepo grains; private final BalanceRepo balances;private final BatchRepo batches;private final MovementRepo movements;private final ReadingRepo readings;private final SupplyNodeRepository nodes;
 @EventListener(ApplicationReadyEvent.class) @Transactional
 public void seed(){
  if(grains.count()==0){String[][] a={{"PADDY","稻谷"},{"WHEAT","小麦"},{"CORN","玉米"},{"RICE","大米"}};for(String[] v:a){Grain g=new Grain();g.setCode(v[0]);g.setName(v[1]);g.setUnit("吨");g.setRemark("课程演示品种");grains.save(g);}}
  if(rooms.count()>0)return;
  var all=nodes.findAll().stream().filter(n->n.getType()==NodeType.WAREHOUSE).toList();if(all.size()<2)throw new IllegalStateException("需要至少两个粮库节点");
  SupplyNode main=all.stream().filter(n->n.getCode().equals("WH-002")).findFirst().orElse(all.get(0)),other=all.stream().filter(n->!n.getId().equals(main.getId())).findFirst().orElseThrow();
  Room a=room("A01","一号仓房",main,"300"),b=room("A02","二号仓房",main,"300"),c=room("B01","调拨备用仓",other,"400");
  opening(a,"PADDY","100","20");opening(a,"CORN","10","15");opening(b,"WHEAT","80","20");opening(c,"RICE","150","30");
  reading(a,"26","65");reading(b,"32","82");reading(c,"24","60");
 }
 private Room room(String code,String name,SupplyNode n,String cap){Room r=new Room();r.setCode(code);r.setName(name);r.setWarehouse(n);r.setCapacity(new BigDecimal(cap));return rooms.save(r);}
 private void opening(Room r,String code,String qty,String min){
  Grain g=grains.findByCode(code).orElseThrow();BigDecimal q=new BigDecimal(qty);Balance balance=new Balance();balance.setRoom(r);balance.setGrain(g);balance.setQuantity(q);balance.setMinStock(new BigDecimal(min));balances.save(balance);
  String lot="OPEN-"+r.getCode()+"-"+code;LocalDate day=LocalDate.now().minusDays(10);Batch b=new Batch();b.setRoom(r);b.setGrain(g);b.setBatchNo(lot);b.setProductionDate(LocalDate.now().minusDays(40));b.setReceivedOn(day);b.setReceivedQuantity(q);b.setRemaining(q);batches.save(b);
  Movement m=new Movement();m.setRoom(r);m.setGrain(g);m.setRequestKey("SEED:"+lot);m.setDocumentNo(lot);m.setDirection("IN");m.setDelta(q);m.setBusinessDate(day);m.setOperatorName("system");m.setBatchDetails(lot);m.setRemark("课程演示期初入库");movements.save(m);
 }
 private void reading(Room r,String t,String h){Reading v=new Reading();v.setRoom(r);v.setTemperature(new BigDecimal(t));v.setHumidity(new BigDecimal(h));v.setRecordedAt(LocalDateTime.now());v.setOperatorName("system");readings.save(v);}
}
