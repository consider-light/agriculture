package com.grainshield.warehouse;

import com.grainshield.entity.SysUser;
import com.grainshield.enums.Role;
import com.grainshield.service.CurrentUserService;
import com.grainshield.service.OperationLogService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 手工事务还原：以业务流水为单位整单红冲。
 * 规则：只支持入库/出库、只允许三天内、仅管理员、存在后续依赖直接拒绝、原单据不删除。
 */
@Service @RequiredArgsConstructor @Transactional
public class ReversalService {
 private static final int WINDOW_DAYS=2; // 含今天共三天：今天、昨天、前天
 private static final BigDecimal ZERO=new BigDecimal("0.00");
 private final MovementRepo movements; private final MovementLineRepo lines;
 private final BatchRepo batches; private final BalanceRepo balances; private final RoomRepo rooms;
 private final ReversalRepo reversals; private final CurrentUserService users;
 private final OperationLogService logs; private final StockAlertService stockAlerts;

 private SysUser admin(){
  SysUser u=users.requireCurrentUser();
  if(u.getRole()!=Role.ADMIN)throw new AccessDeniedException("仅管理员可以还原单据");
  return u;
 }
 private Map<String,Object> m(Object... v){Map<String,Object> r=new LinkedHashMap<>();for(int i=0;i<v.length;i+=2)r.put((String)v[i],v[i+1]);return r;}

 /** 近三天内可还原的入库/出库单据，附带影响预览。 */
 public List<Map<String,Object>> reversible(Long roomId){
  admin();LocalDate from=LocalDate.now().minusDays(WINDOW_DAYS);
  List<Map<String,Object>> result=new ArrayList<>();
  for(Movement v:movements.findAll()){
   if(!List.of("IN","OUT").contains(v.getDirection()))continue;
   if(roomId!=null&&!roomId.equals(v.getRoom().getId()))continue;
   if(v.getBusinessDate().isBefore(from))continue;
   if(reversals.existsByMovementId(v.getId()))continue;
   Check c=check(v);
   var row=m("id",v.getId(),"documentNo",v.getDocumentNo(),"direction",v.getDirection(),
    "roomId",v.getRoom().getId(),"roomName",v.getRoom().getName(),"warehouseName",v.getRoom().getWarehouse().getName(),
    "grainId",v.getGrain().getId(),"grainName",v.getGrain().getName(),"unit",v.getGrain().getUnit(),
    "quantity",v.getDelta().abs(),"businessDate",v.getBusinessDate(),"operator",v.getOperatorName(),
    "batchSummary",c.batchSummary(),"balanceQuantity",c.balance(),"balanceAfter",c.after(),
    "reversible",c.ok(),"blockReason",c.reason());
   result.add(row);
  }
  result.sort(Comparator.comparing(r->((LocalDate)r.get("businessDate")),Comparator.reverseOrder()));
  return result;
 }

 /** 已还原记录。 */
 public List<Map<String,Object>> history(){
  admin();List<Map<String,Object>> result=new ArrayList<>();
  for(Reversal r:reversals.findAllByOrderByIdDesc()){
   Movement v=r.getMovement();
   result.add(m("id",r.getId(),"documentNo",r.getDocumentNo(),"sourceDocumentNo",v.getDocumentNo(),
    "roomName",v.getRoom().getName(),"grainName",v.getGrain().getName(),"quantity",r.getQuantity(),
    "reason",r.getReason(),"operator",r.getOperatorName(),"businessDate",r.getBusinessDate(),"createdAt",r.getCreatedAt()));
  }
  return result;
 }

 public Map<String,Object> reverse(Long movementId,String reason){
  SysUser user=admin();
  Movement v=movements.findById(movementId).orElseThrow(()->new EntityNotFoundException("单据不存在"));
  if(!List.of("IN","OUT").contains(v.getDirection()))throw new IllegalArgumentException("当前只支持入库单与出库单的还原");
  if(reversals.existsByMovementId(v.getId()))throw new IllegalArgumentException("该单据已还原，不能重复操作");
  if(v.getBusinessDate().isBefore(LocalDate.now().minusDays(WINDOW_DAYS)))throw new IllegalArgumentException("超过三天还原期限，请通过新的出入库单据调整");

  Room room=rooms.locked(v.getRoom().getId()).orElseThrow(()->new EntityNotFoundException("仓房不存在"));
  Check c=check(v);
  if(!c.ok())throw new IllegalArgumentException(c.reason());

  Balance balance=balances.findByRoomIdAndGrainId(room.getId(),v.getGrain().getId()).orElseThrow(()->new IllegalStateException("库存记录不存在"));
  BigDecimal qty=v.getDelta().abs();
  if("IN".equals(v.getDirection())){
   balance.setQuantity(balance.getQuantity().subtract(qty));
   for(Object[] part:c.parts()){
    Batch b=(Batch)part[0];BigDecimal take=(BigDecimal)part[1];
    b.setRemaining(b.getRemaining().subtract(take));
    b.setReceivedQuantity(b.getReceivedQuantity().subtract(take).max(ZERO));
    batches.save(b);
   }
  }else{
   balance.setQuantity(balance.getQuantity().add(qty));
   for(Object[] part:c.parts()){
    Batch b=(Batch)part[0];BigDecimal add=(BigDecimal)part[1];
    b.setRemaining(b.getRemaining().add(add));
    batches.save(b);
   }
  }
  balances.save(balance);

  Movement rev=new Movement();
  rev.setRoom(room);rev.setGrain(v.getGrain());rev.setDirection("REVERSAL");
  rev.setDelta("IN".equals(v.getDirection())?qty.negate():qty);
  rev.setBusinessDate(LocalDate.now());
  rev.setRequestKey("REV:"+v.getId());
  rev.setDocumentNo("HZ"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))+UUID.randomUUID().toString().substring(0,4).toUpperCase());
  rev.setOperatorName(user.getUsername());
  rev.setBatchDetails("还原 "+v.getDocumentNo());
  rev.setRemark(reason);
  rev=movements.save(rev);

  Reversal r=new Reversal();
  r.setDocumentNo(rev.getDocumentNo());r.setMovement(v);r.setDirection(v.getDirection());
  r.setQuantity(qty);r.setReason(reason);r.setOperatorName(user.getUsername());r.setBusinessDate(LocalDate.now());
  reversals.save(r);

  stockAlerts.evaluate(room,v.getGrain());
  logs.log("仓储还原","撤销单据",v.getDocumentNo()+" 还原"+qty.setScale(2)+"吨，原因："+reason);

  return m("reversalDocumentNo",rev.getDocumentNo(),"sourceDocumentNo",v.getDocumentNo(),
   "quantity",qty,"balanceAfter",balance.getQuantity(),"direction",v.getDirection());
 }

 private record Check(boolean ok,String reason,BigDecimal balance,BigDecimal after,List<Object[]> parts,String batchSummary){}

 /** 可行性判定：只读，不做任何写入。 */
 private Check check(Movement v){
  BigDecimal qty=v.getDelta().abs();
  Balance balance=balances.findByRoomIdAndGrainId(v.getRoom().getId(),v.getGrain().getId()).orElse(null);
  BigDecimal current=balance==null?ZERO:balance.getQuantity();
  List<Object[]> acc=new ArrayList<>();List<String> summary=new ArrayList<>();
  if("IN".equals(v.getDirection())){
   Optional<Batch> found=batches.findByRoomIdAndGrainIdAndBatchNo(v.getRoom().getId(),v.getGrain().getId(),v.getBatchDetails());
   if(found.isEmpty())return new Check(false,"原批次记录不存在，无法整单还原",current,current,null,"-");
   Batch b=found.get();
   summary.add(b.getBatchNo()+" 剩余"+b.getRemaining().setScale(2));
   if(b.getRemaining().compareTo(qty)<0)return new Check(false,"该批次已被后续业务消耗，剩余不足，无法整单还原",current,current,null,String.join("；",summary));
   if(current.compareTo(qty)<0)return new Check(false,"当前库存不足，还原后将为负数",current,current,null,String.join("；",summary));
   acc.add(new Object[]{b,qty});
   return new Check(true,null,current,current.subtract(qty),acc,String.join("；",summary));
  }
  List<Object[]> parsed=parts(v);
  if(parsed.isEmpty())return new Check(false,"缺少批次明细，无法还原",current,current,null,"-");
  for(Object[] p:parsed){
   Batch b=(Batch)p[0];
   summary.add(b.getBatchNo()+" 剩余"+b.getRemaining().setScale(2));
   acc.add(p);
  }
  return new Check(true,null,current,current.add(qty),acc,String.join("；",summary));
 }

 /** 出库单的批次明细：优先用结构化行，历史数据回退解析文本。 */
 private List<Object[]> parts(Movement v){
  List<Object[]> result=new ArrayList<>();
  List<MovementLine> stored=lines.findByMovementIdOrderByIdAsc(v.getId());
  if(!stored.isEmpty()){
   for(MovementLine l:stored)result.add(new Object[]{l.getBatch(),l.getQuantity()});
   return result;
  }
  String text=v.getBatchDetails();
  if(text==null||text.isBlank())return result;
  for(String piece:text.split("；")){
   int idx=piece.lastIndexOf(':');
   if(idx<=0)continue;
   String no=piece.substring(0,idx);BigDecimal q;
   try{q=new BigDecimal(piece.substring(idx+1).trim());}catch(NumberFormatException e){continue;}
   Optional<Batch> b=batches.findByRoomIdAndGrainIdAndBatchNo(v.getRoom().getId(),v.getGrain().getId(),no);
   b.ifPresent(x->result.add(new Object[]{x,q}));
  }
  return result;
 }
}
