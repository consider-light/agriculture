package com.grainshield.warehouse;
import com.fasterxml.jackson.databind.*;
import com.grainshield.entity.SupplyNode;
import com.grainshield.repository.SupplyNodeRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:warehouse-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=15000","spring.jpa.hibernate.ddl-auto=create-drop","logging.level.root=WARN"})
@AutoConfigureMockMvc
class WarehouseFlowTests {
 @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired SupplyNodeRepository nodes;@Autowired GrainRepo grains;@Autowired BalanceRepo balances;@Autowired RoomRepo rooms;
 private String key(){return UUID.randomUUID().toString();}
 private Map<String,Object> m(Object... v){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<v.length;i+=2)m.put((String)v[i],v[i+1]);return m;}
 private ResultActions call(String who,HttpMethod method,String path,Object body)throws Exception{
  MockHttpServletRequestBuilder r=org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(method,path);
  if(who!=null)r.with(user(who).roles(switch(who){case "admin"->"ADMIN";case "node"->"NODE_MANAGER";default->"DISPATCHER";}));
  if(body!=null)r.contentType("application/json").content(json.writeValueAsBytes(body));return mvc.perform(r);
 }
 private JsonNode ok(String who,HttpMethod method,String path,Object body)throws Exception{
  String s=call(who,method,path,body).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);return json.readTree(s).get("data");
 }
 private Long warehouse(boolean own){return nodes.findAll().stream().filter(n->own?"WH-002".equals(n.getCode()):"WH-001".equals(n.getCode())).findFirst().orElseThrow().getId();}
 private long room(boolean own,String capacity)throws Exception{return ok("admin",HttpMethod.POST,"/api/warehouse/rooms",m("code","TC"+key().substring(0,14),"name","测试仓房","warehouseId",warehouse(own),"capacity",capacity,"maxTemperature","30","maxHumidity","75")).get("id").asLong();}
 private long grain(){return grains.findByCode("PADDY").orElseThrow().getId();}
 private Map<String,Object> receipt(long room,String qty,String batch,LocalDate day,LocalDate production,String key){return m("roomId",room,"grainId",grain(),"quantity",qty,"businessDate",day,"productionDate",production,"batchNo",batch,"requestKey",key,"remark","自动化测试");}
 private void receive(long room,String qty,String batch)throws Exception{ok("admin",HttpMethod.POST,"/api/warehouse/receipts",receipt(room,qty,batch,LocalDate.now(),LocalDate.now().minusDays(5),key()));}
 private BigDecimal stock(long r)throws Exception{return ok("admin",HttpMethod.GET,"/api/warehouse/stocks?roomId="+r+"&grainId="+grain(),null).get(0).get("quantity").decimalValue();}
 private long request(long r,String qty)throws Exception{return ok("node",HttpMethod.POST,"/api/warehouse/outbounds",m("roomId",r,"grainId",grain(),"quantity",qty,"businessDate",LocalDate.now(),"requestKey",key())).get("id").asLong();}
 private JsonNode decide(long id,String action)throws Exception{return ok("admin",HttpMethod.POST,"/api/warehouse/outbounds/"+id+"/decision",m("decision",action,"note","测试审批"));}
 private void eq(String expected,BigDecimal actual){assertEquals(0,new BigDecimal(expected).compareTo(actual));}
 @Test @DisplayName("WB07 入库三账一致和重复提交幂等") void receiptLedger()throws Exception{
  long r=room(true,"1000");Map<String,Object> in=receipt(r,"20","LOT-"+key(),LocalDate.now(),LocalDate.now().minusDays(5),key());
  JsonNode one=ok("node",HttpMethod.POST,"/api/warehouse/receipts",in),two=ok("node",HttpMethod.POST,"/api/warehouse/receipts",in);
  assertEquals(one.get("id"),two.get("id"));eq("20",stock(r));
  assertEquals(1,ok("admin",HttpMethod.GET,"/api/warehouse/movements?roomId="+r,null).size());
  eq("20",ok("admin",HttpMethod.GET,"/api/warehouse/batches?roomId="+r,null).get(0).get("remaining").decimalValue());
  assertEquals("node",one.get("operator").asText());
  in.put("quantity","21");call("node",HttpMethod.POST,"/api/warehouse/receipts",in).andExpect(status().isBadRequest());eq("20",stock(r));
 }
 @Test @DisplayName("WB08 非法数量及日期均无库存变更") void invalidReceipt()throws Exception{
  long r=room(true,"1000");
  for(String q:List.of("0","-1","1.001","1000000000"))call("node",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,q,"BAD",LocalDate.now(),LocalDate.now(),key())).andExpect(status().isBadRequest());
  call("node",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,"1","BAD",LocalDate.now().plusDays(1),LocalDate.now(),key())).andExpect(status().isBadRequest());
  call("node",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,"1","BAD",LocalDate.now().minusDays(2),LocalDate.now(),key())).andExpect(status().isBadRequest());
  eq("0",stock(r));assertEquals(0,ok("admin",HttpMethod.GET,"/api/warehouse/movements?roomId="+r,null).size());
 }
 @Test @DisplayName("WB09 后端角色与仓房越权拒绝") void permissions()throws Exception{
  long own=room(true,"100"),other=room(false,"100");
  call(null,HttpMethod.GET,"/api/warehouse/overview",null).andExpect(status().isForbidden());
  call("node",HttpMethod.POST,"/api/warehouse/rooms",m("code","X","name","X","warehouseId",warehouse(true),"capacity",100,"maxTemperature",30,"maxHumidity",75)).andExpect(status().isForbidden());
  call("dispatcher",HttpMethod.POST,"/api/warehouse/receipts",receipt(own,"1","X",LocalDate.now(),LocalDate.now(),key())).andExpect(status().isForbidden());
  call("node",HttpMethod.POST,"/api/warehouse/receipts",receipt(other,"1","X",LocalDate.now(),LocalDate.now(),key())).andExpect(status().isForbidden());
  call("node",HttpMethod.GET,"/api/warehouse/stocks?roomId="+other,null).andExpect(status().isForbidden());
  assertTrue(ok("node",HttpMethod.GET,"/api/warehouse/rooms",null).findValues("warehouseId").stream().allMatch(n->n.asLong()==warehouse(true)));
 }
 @Test @DisplayName("WB10 审批扣减、边界预警与补货解除") void approvalAndAlert()throws Exception{
  long r=room(true,"1000");receive(r,"100","LOT");ok("admin",HttpMethod.PUT,"/api/warehouse/thresholds",m("roomId",r,"grainId",grain(),"minStock",90));
  long id=request(r,"15");eq("100",stock(r));call("node",HttpMethod.POST,"/api/warehouse/outbounds/"+id+"/decision",m("decision","APPROVE")).andExpect(status().isForbidden());
  assertEquals("APPROVED",decide(id,"APPROVE").get("status").asText());eq("85",stock(r));decide(id,"APPROVE");eq("85",stock(r));
  assertTrue(ok("admin",HttpMethod.GET,"/api/warehouse/stocks?roomId="+r+"&grainId="+grain(),null).get(0).get("low").asBoolean());
  receive(r,"5","REPLENISH");eq("90",stock(r));assertFalse(ok("admin",HttpMethod.GET,"/api/warehouse/stocks?roomId="+r+"&grainId="+grain(),null).get(0).get("low").asBoolean());
 }
 @Test @DisplayName("WB11 驳回不扣库存且禁止逆转审批") void rejection()throws Exception{
  long r=room(true,"1000");receive(r,"10","LOT");long id=request(r,"5");assertEquals("REJECTED",decide(id,"REJECT").get("status").asText());decide(id,"REJECT");eq("10",stock(r));
  call("admin",HttpMethod.POST,"/api/warehouse/outbounds/"+id+"/decision",m("decision","APPROVE")).andExpect(status().isBadRequest());
  assertEquals(1,ok("admin",HttpMethod.GET,"/api/warehouse/movements?roomId="+r,null).size());
 }
 @Test @DisplayName("WB12 不足及过时申请拒绝且事务不半扣") void insufficient()throws Exception{
  long r=room(true,"100");receive(r,"5","LOT");
  call("node",HttpMethod.POST,"/api/warehouse/outbounds",m("roomId",r,"grainId",grain(),"quantity","6","businessDate",LocalDate.now(),"requestKey",key())).andExpect(status().isBadRequest());
  long first=request(r,"5"),second=request(r,"5");decide(first,"APPROVE");eq("0",stock(r));
  call("admin",HttpMethod.POST,"/api/warehouse/outbounds/"+second+"/decision",m("decision","APPROVE")).andExpect(status().isBadRequest());eq("0",stock(r));
 }
 @Test @DisplayName("WB13 FIFO跨批次出库与库龄") void fifo()throws Exception{
  long r=room(true,"100");LocalDate d=LocalDate.now();
  ok("admin",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,"5","FIRST",d.minusDays(2),d.minusDays(3),key()));
  ok("admin",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,"10","SECOND",d.minusDays(1),d.minusDays(2),key()));
  decide(request(r,"8"),"APPROVE");eq("7",stock(r));JsonNode bs=ok("admin",HttpMethod.GET,"/api/warehouse/batches?roomId="+r,null);
  eq("0",bs.get(0).get("remaining").decimalValue());eq("7",bs.get(1).get("remaining").decimalValue());assertEquals(3,bs.get(0).get("ageDays").asLong());
  assertTrue(ok("admin",HttpMethod.GET,"/api/warehouse/movements?roomId="+r,null).toString().contains("FIRST:5.00"));
 }
 @Test @DisplayName("WB14 库容恰好与超容回滚") void capacity()throws Exception{
  long r=room(true,"10");receive(r,"10","LOT");call("admin",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,"0.01","EXCEED",LocalDate.now(),LocalDate.now(),key())).andExpect(status().isBadRequest());eq("10",stock(r));
  JsonNode room=ok("admin",HttpMethod.GET,"/api/warehouse/rooms",null);String code="";for(JsonNode n:room)if(n.get("id").asLong()==r)code=n.get("code").asText();
  call("admin",HttpMethod.PUT,"/api/warehouse/rooms/"+r,m("code",code,"name","更新仓房","warehouseId",warehouse(true),"capacity",9,"maxTemperature",30,"maxHumidity",75)).andExpect(status().isBadRequest());
 }
 @Test @DisplayName("WB15 跨粮库调拨守恒及幂等") void transfer()throws Exception{
  long from=room(true,"100"),to=room(false,"100");receive(from,"20","ORIGIN");
  Map<String,Object> in=m("sourceRoomId",from,"targetRoomId",to,"grainId",grain(),"quantity","7","businessDate",LocalDate.now(),"requestKey",key());
  call("node",HttpMethod.POST,"/api/warehouse/transfers",in).andExpect(status().isForbidden());
  JsonNode one=ok("admin",HttpMethod.POST,"/api/warehouse/transfers",in),two=ok("admin",HttpMethod.POST,"/api/warehouse/transfers",in);assertEquals(one.get("id"),two.get("id"));eq("13",stock(from));eq("7",stock(to));
  assertEquals("ORIGIN",ok("admin",HttpMethod.GET,"/api/warehouse/batches?roomId="+to,null).get(0).get("batchNo").asText());
  in.put("quantity","8");call("admin",HttpMethod.POST,"/api/warehouse/transfers",in).andExpect(status().isBadRequest());eq("13",stock(from));
 }
 @Test @DisplayName("WB16 调拨同仓、超容及批次冲突均回滚") void transferRollback()throws Exception{
  long from=room(true,"100"),to=room(false,"5");receive(from,"20","COLLIDE");receive(to,"4","COLLIDE");
  Map<String,Object> in=m("sourceRoomId",from,"targetRoomId",to,"grainId",grain(),"quantity","2","businessDate",LocalDate.now(),"requestKey",key());
  call("admin",HttpMethod.POST,"/api/warehouse/transfers",in).andExpect(status().isBadRequest());eq("20",stock(from));eq("4",stock(to));
  in.put("targetRoomId",from);call("admin",HttpMethod.POST,"/api/warehouse/transfers",in).andExpect(status().isBadRequest());
  long dest=room(false,"100");ok("admin",HttpMethod.POST,"/api/warehouse/receipts",receipt(dest,"1","COLLIDE",LocalDate.now(),LocalDate.now().minusDays(2),key()));
  in.put("targetRoomId",dest);in.put("requestKey",key());call("admin",HttpMethod.POST,"/api/warehouse/transfers",in).andExpect(status().isBadRequest());eq("20",stock(from));eq("1",stock(dest));
 }
 @Test @DisplayName("WB17 温湿度阈值、解除与非法值") void environmental()throws Exception{
  long r=room(true,"100");
  ok("node",HttpMethod.POST,"/api/warehouse/readings",m("roomId",r,"temperature","30","humidity","75"));
  assertTrue(ok("node",HttpMethod.GET,"/api/warehouse/readings",null).findValues("risks").stream().anyMatch(n->n.isArray()&&n.size()==0));
  ok("node",HttpMethod.POST,"/api/warehouse/readings",m("roomId",r,"temperature","30.01","humidity","75.01"));
  long count=0;for(JsonNode n:ok("node",HttpMethod.GET,"/api/warehouse/alerts",null))if(n.get("roomId").asLong()==r)count++;assertEquals(2,count);
  ok("node",HttpMethod.POST,"/api/warehouse/readings",m("roomId",r,"temperature","25","humidity","60"));
  for(JsonNode n:ok("node",HttpMethod.GET,"/api/warehouse/alerts",null))assertNotEquals(r,n.get("roomId").asLong());
  for(String[] v:List.of(new String[]{"81","50"},new String[]{"20","101"},new String[]{"-31","50"}))call("node",HttpMethod.POST,"/api/warehouse/readings",m("roomId",r,"temperature",v[0],"humidity",v[1])).andExpect(status().isBadRequest());
 }
 @Test @DisplayName("WB18 仓房品种查询、未知记录及非法审批") void queries()throws Exception{
  long r=room(true,"100");JsonNode one=ok("node",HttpMethod.GET,"/api/warehouse/stocks?roomId="+r+"&grainId="+grain(),null);assertEquals(1,one.size());eq("0",one.get(0).get("quantity").decimalValue());
  call("admin",HttpMethod.GET,"/api/warehouse/stocks?roomId=99999999",null).andExpect(status().isBadRequest());
  call("admin",HttpMethod.GET,"/api/warehouse/stocks?grainId=99999999",null).andExpect(status().isBadRequest());
  call("admin",HttpMethod.POST,"/api/warehouse/outbounds/99999999/decision",m("decision","APPROVE")).andExpect(status().isBadRequest());
  call("admin",HttpMethod.POST,"/api/warehouse/outbounds/1/decision",m("decision","OTHER")).andExpect(status().isBadRequest());
 }
 @Test @DisplayName("WB19 统计报表、CSV与日期范围") void reports()throws Exception{
  long r=room(true,"100");ok("admin",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,"10","OPEN",LocalDate.now().minusDays(3),LocalDate.now().minusDays(5),key()));decide(request(r,"3"),"APPROVE");
  String query="?roomId="+r+"&grainId="+grain()+"&start="+LocalDate.now()+"&end="+LocalDate.now();
  JsonNode row=ok("node",HttpMethod.GET,"/api/warehouse/reports"+query,null).get(0);eq("10",row.get("opening").decimalValue());eq("3",row.get("outbound").decimalValue());eq("7",row.get("closing").decimalValue());eq("7",stock(r));
  byte[] csv=call("node",HttpMethod.GET,"/api/warehouse/reports/export"+query,null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
  assertTrue(new String(csv,StandardCharsets.UTF_8).startsWith("\ufeff粮库,仓房"));
  call("admin",HttpMethod.GET,"/api/warehouse/reports?start=2026-12-01&end=2026-01-01",null).andExpect(status().isBadRequest());
 }
 @Test @DisplayName("WB20 品种和仓房新增修改删除及唯一约束") void catalogs()throws Exception{
  String code="G"+key().substring(0,10);Map<String,Object> in=m("code",code,"name","测试粮食"+code,"unit","吨","remark","资料维护");
  long id=ok("admin",HttpMethod.POST,"/api/warehouse/grains",in).get("id").asLong();in.put("remark","修改成功");assertEquals("修改成功",ok("admin",HttpMethod.PUT,"/api/warehouse/grains/"+id,in).get("remark").asText());
  call("admin",HttpMethod.POST,"/api/warehouse/grains",in).andExpect(status().isBadRequest());in.put("unit","千克");call("admin",HttpMethod.PUT,"/api/warehouse/grains/"+id,in).andExpect(status().isBadRequest());
  ok("admin",HttpMethod.DELETE,"/api/warehouse/grains/"+id,null);
  long r=room(true,"100");ok("admin",HttpMethod.DELETE,"/api/warehouse/rooms/"+r,null);
  call("node",HttpMethod.POST,"/api/warehouse/grains",in).andExpect(status().isForbidden());
 }
 @Test @DisplayName("WB21 批次账损坏时整笔审批回滚") void inconsistentBatchRollback()throws Exception{
  long r=room(true,"100");Balance bad=new Balance();bad.setRoom(rooms.findById(r).orElseThrow());bad.setGrain(grains.findById(grain()).orElseThrow());bad.setQuantity(new BigDecimal("10"));balances.saveAndFlush(bad);
  long id=request(r,"5");call("admin",HttpMethod.POST,"/api/warehouse/outbounds/"+id+"/decision",m("decision","APPROVE")).andExpect(status().isBadRequest());eq("10",stock(r));assertEquals(0,ok("admin",HttpMethod.GET,"/api/warehouse/movements?roomId="+r,null).size());
 }
 @Test @DisplayName("WB22 并发审批不能超卖") void concurrentApprovals()throws Exception{
  long r=room(true,"100");receive(r,"20","LOT");long one=request(r,"15"),two=request(r,"15");
  try(ExecutorService pool=Executors.newFixedThreadPool(2)){
   Future<Integer> a=pool.submit(()->call("admin",HttpMethod.POST,"/api/warehouse/outbounds/"+one+"/decision",m("decision","APPROVE")).andReturn().getResponse().getStatus());
   Future<Integer> b=pool.submit(()->call("admin",HttpMethod.POST,"/api/warehouse/outbounds/"+two+"/decision",m("decision","APPROVE")).andReturn().getResponse().getStatus());
   List<Integer> codes=new ArrayList<>(List.of(a.get(15,TimeUnit.SECONDS),b.get(15,TimeUnit.SECONDS)));Collections.sort(codes);assertEquals(List.of(200,400),codes);
  }eq("5",stock(r));
 }
 @Test @DisplayName("WB23 登录错误返回401而非500") void wrongLogin()throws Exception{
  call(null,HttpMethod.POST,"/api/auth/login",m("username","admin","password","wrong-password")).andExpect(status().isUnauthorized());
 }
 private long movementId(long room,String direction)throws Exception{
  for(JsonNode n:ok("admin",HttpMethod.GET,"/api/warehouse/movements?roomId="+room,null))if(direction.equals(n.get("direction").asText()))return n.get("id").asLong();
  throw new IllegalStateException("未找到流水");
 }
 private ResultActions reverse(String who,long movementId,String reason)throws Exception{
  return call(who,HttpMethod.POST,"/api/warehouse/reversals",m("movementId",movementId,"reason",reason));
 }
 @Test @DisplayName("WB24 入库整单还原与重复拒绝") void reverseReceipt()throws Exception{
  long r=room(true,"100");receive(r,"20","RV-IN");long id=movementId(r,"IN");
  JsonNode res=ok("admin",HttpMethod.POST,"/api/warehouse/reversals",m("movementId",id,"reason","录入数量错误"));
  assertTrue(res.get("reversalDocumentNo").asText().startsWith("HZ"));
  eq("0",stock(r));
  eq("0",ok("admin",HttpMethod.GET,"/api/warehouse/batches?roomId="+r,null).get(0).get("remaining").decimalValue());
  reverse("admin",id,"重复还原").andExpect(status().isBadRequest());eq("0",stock(r));
  assertEquals(2,ok("admin",HttpMethod.GET,"/api/warehouse/movements?roomId="+r,null).size());
 }
 @Test @DisplayName("WB25 出库还原按原批次回补") void reverseOutbound()throws Exception{
  long r=room(true,"100");receive(r,"20","RV-OUT");decide(request(r,"5"),"APPROVE");eq("15",stock(r));
  long id=movementId(r,"OUT");
  ok("admin",HttpMethod.POST,"/api/warehouse/reversals",m("movementId",id,"reason","客户取消出库"));
  eq("20",stock(r));
  eq("20",ok("admin",HttpMethod.GET,"/api/warehouse/batches?roomId="+r,null).get(0).get("remaining").decimalValue());
  assertEquals(1,ok("admin",HttpMethod.GET,"/api/warehouse/reversible?roomId="+r,null).size());
 }
 @Test @DisplayName("WB26 超三天与越权均拒绝") void reverseWindowAndRole()throws Exception{
  long r=room(true,"100");
  ok("admin",HttpMethod.POST,"/api/warehouse/receipts",receipt(r,"5","OLD",LocalDate.now().minusDays(3),LocalDate.now().minusDays(8),key()));
  long id=movementId(r,"IN");
  reverse("admin",id,"超过期限").andExpect(status().isBadRequest());
  boolean listed=false;for(JsonNode n:ok("admin",HttpMethod.GET,"/api/warehouse/reversible",null))if(n.get("id").asLong()==id)listed=true;
  assertFalse(listed,"超期单据不应出现在可还原列表");
  long fresh=room(true,"100");receive(fresh,"5","NEW-ONE");long okId=movementId(fresh,"IN");
  reverse("node",okId,"越权还原").andExpect(status().isForbidden());
  eq("5",stock(fresh));
 }
 @Test @DisplayName("WB27 批次已被后续消耗时拒绝整单还原") void reverseBlockedByDependency()throws Exception{
  long r=room(true,"100");receive(r,"20","DEP");long inId=movementId(r,"IN");
  decide(request(r,"15"),"APPROVE");eq("5",stock(r));
  reverse("admin",inId,"库存已被使用").andExpect(status().isBadRequest());
  eq("5",stock(r));
 }
}

