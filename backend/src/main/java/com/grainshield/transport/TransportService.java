package com.grainshield.transport;
import com.fasterxml.jackson.databind.*;import com.grainshield.entity.*;import com.grainshield.enums.*;
import com.grainshield.repository.*;import com.grainshield.service.*;
import lombok.RequiredArgsConstructor;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.context.event.ApplicationReadyEvent;import org.springframework.context.event.EventListener;import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.core.io.ClassPathResource;import java.time.*;import java.math.BigDecimal;import java.util.*;
@Service @RequiredArgsConstructor
public class TransportService{
 private final RoadGeometryRepo roads;private final TransportTaskRepo tasks;private final SimulationControlRepo controls;
 private final SupplyNodeRepository nodes;private final VehicleRepository vehicles;private final InventoryRepository inventories;
 private final com.grainshield.warehouse.BalanceRepo warehouseBalances;private final ObjectMapper json;private final CurrentUserService users;private final AccessService access;private final OperationLogService logs;
 private final Map<String,RuntimeRoad> geometry=new HashMap<>();
 private record RuntimeRoad(List<double[]> coordinates,double[] cumulative){}
 private Map<String,Object> m(Object... values){Map<String,Object> r=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)r.put((String)values[i],values[i+1]);return r;}
 private synchronized RuntimeRoad road(RoadGeometry r){
  return geometry.computeIfAbsent(r.getCode(),key->{try{List<double[]> p=new ArrayList<>();for(JsonNode v:json.readTree(r.getCoordinates()))p.add(new double[]{v.get(0).asDouble(),v.get(1).asDouble()});return new RuntimeRoad(p,RoadMath.cumulative(p));}catch(Exception e){throw new IllegalStateException("道路缓存不可读取："+key,e);}});
 }
 private void position(TransportTask t,Instant now,SimulationControl control){
  var path=road(t.getRoad());var p=RoadMath.at(path.coordinates(),path.cumulative(),t.getProgress());
  t.setLongitude(p.longitude());t.setLatitude(p.latitude());t.setBearing(p.bearing());t.setPositionAt(now);
  double remain=(1-t.getProgress())*t.getRoad().getDistanceMeters();
  t.setEta(now.plusSeconds((long)(remain/Math.max(1,t.getSpeedKmh()/3.6*control.getTimeScale()))));
 }
 @EventListener(ApplicationReadyEvent.class) @Transactional
 public void initialize()throws Exception{
  if(controls.findById("WUHAN").isPresent())return;
  Map<String,SupplyNode> byCode=new HashMap<>();for(var n:nodes.findAll())byCode.put(n.getCode(),n);
  JsonNode cached=json.readTree(new ClassPathResource("transport/road-cache.json").getInputStream());
  List<RoadGeometry> built=new ArrayList<>();
  for(var v:cached){SupplyNode a=byCode.get(v.get("sourceNodeCode").asText()),b=byCode.get(v.get("targetNodeCode").asText());if(a==null||b==null)continue;
   RoadGeometry r=new RoadGeometry();r.setCode(v.get("routeCode").asText());r.setName(v.get("routeName").asText());r.setSourceNode(a);r.setTargetNode(b);r.setCoordinates(v.get("geometry").get("coordinates").toString());r.setDistanceMeters(v.get("distanceMeters").asDouble());r.setDurationSeconds(v.get("durationSeconds").asDouble());r.setDataSource("OSRM / OpenStreetMap");r.setSourceUrl(v.get("url").asText());built.add(roads.save(r));}
  if(built.isEmpty())return;
  var c=new SimulationControl();c.setLastTick(Instant.now());controls.save(c);Instant now=Instant.now();
  List<Vehicle> fleet=new ArrayList<>();
  for(int i=0;i<24;i++){
   Vehicle v=new Vehicle();v.setPlateNumber(String.format("SIM-%03d",i+1));v.setLoadCapacity(BigDecimal.valueOf(20+i%4*5));v.setCurrentNode(built.get(i%built.size()).getSourceNode());v.setCurrentLocation("武汉道路仿真");v.setStatus(VehicleStatus.AVAILABLE);fleet.add(vehicles.save(v));
   var t=create("SIM-T"+String.format("%03d",i+1),built.get(i%built.size()),v,i,true);
   resetTask(t,i,c,now);tasks.save(t);
  }
  for(int i=0;i<96;i++){
   var t=create("SIM-H"+String.format("%03d",i+1),built.get(i%built.size()),fleet.get(i%fleet.size()),i,false);
   t.setStatus("COMPLETED");t.setProgress(1);t.setSignedOff(i%5!=0);t.setBusinessDate(LocalDate.now().minusDays(i%7));position(t,now,c);tasks.save(t);
  }
 }
 private TransportTask create(String code,RoadGeometry road,Vehicle vehicle,int i,boolean current){
  var t=new TransportTask();t.setCode(code);t.setOrderNo(code.replace("SIM-","SIM-O"));t.setRoad(road);t.setVehicle(vehicle);t.setCurrentRun(current);t.setBusinessDate(LocalDate.now());
  t.setGrainType(new String[]{"稻谷","小麦","玉米","大米"}[i%4]);t.setQuantity(12+i%9);t.setSpeedKmh(32+i%7*3);return t;
 }
 private void resetTask(TransportTask t,int i,SimulationControl c,Instant now){
  int k=i%12;String status=k<7?"IN_TRANSIT":new String[]{"WAIT_DISPATCH","WAIT_LOADING","UNLOADING","COMPLETED","EXCEPTION"}[k-7];
  if(i==5)status="EXCEPTION";
  t.setStatus(status);t.setProgress(status.equals("COMPLETED")||status.equals("UNLOADING")?1:status.startsWith("WAIT")?0:.1+(i%7)*.11);
  t.setBusinessDate(LocalDate.now());t.setSignedOff(status.equals("COMPLETED")&&i<12);t.setExceptionType(status.equals("EXCEPTION")?(i==5?"运输超时":i<12?"定位中断":"长时间停留"):null);t.setPhaseSeconds(0);position(t,now,c);syncVehicle(t);
 }
 private void syncVehicle(TransportTask t){var v=t.getVehicle();v.setStatus(t.getStatus().equals("EXCEPTION")?VehicleStatus.MAINTENANCE:t.getStatus().equals("IN_TRANSIT")||t.getStatus().equals("UNLOADING")?VehicleStatus.IN_TRANSIT:VehicleStatus.AVAILABLE);}
 @Scheduled(fixedDelayString="${app.transport.tick-ms:2000}",initialDelayString="${app.transport.initial-delay-ms:6000}") @Transactional
 public void tick(){
  var maybe=controls.locked();if(maybe.isEmpty())return;var c=maybe.get();Instant now=Instant.now();
  double seconds=c.getLastTick()==null?2:Math.max(0,Math.min(2.5,Duration.between(c.getLastTick(),now).toMillis()/1000.0));c.setLastTick(now);
  if(!c.isPlaying())return;
  for(var t:tasks.findByCurrentRunTrue()){
   switch(t.getStatus()){
    case "IN_TRANSIT"->{t.setProgress(RoadMath.advance(t.getProgress(),t.getSpeedKmh(),seconds,c.getTimeScale(),t.getRoad().getDistanceMeters()));if(t.getProgress()>=1){t.setStatus("UNLOADING");t.setPhaseSeconds(0);}}
    case "WAIT_LOADING","UNLOADING"->{t.setPhaseSeconds(t.getPhaseSeconds()+seconds);if(t.getPhaseSeconds()>=30){t.setStatus(t.getStatus().equals("WAIT_LOADING")?"IN_TRANSIT":"COMPLETED");t.setSignedOff(t.getStatus().equals("COMPLETED"));t.setPhaseSeconds(0);}}
    case "COMPLETED"->{
     t.setPhaseSeconds(t.getPhaseSeconds()+seconds);
     if(t.getPhaseSeconds()>=30){
      var history=create("SIM-C"+UUID.randomUUID().toString().replace("-","").substring(0,24),t.getRoad(),t.getVehicle(),0,false);
      history.setOrderNo(t.getOrderNo());history.setGrainType(t.getGrainType());history.setQuantity(t.getQuantity());history.setStatus("COMPLETED");history.setProgress(1);history.setSignedOff(t.isSignedOff());history.setPositionAt(now);history.setEta(now);history.setLongitude(t.getLongitude());history.setLatitude(t.getLatitude());history.setBearing(t.getBearing());tasks.save(history);
      t.setBusinessDate(LocalDate.now());t.setOrderNo("SIM-O"+t.getVehicle().getPlateNumber()+"-"+now.getEpochSecond());t.setStatus("WAIT_LOADING");t.setProgress(0);t.setSignedOff(false);t.setPhaseSeconds(0);
     }
    }
    default->{}
   }
   if(!t.getStatus().equals("EXCEPTION"))position(t,now,c);
   syncVehicle(t);
  }
 }
 private boolean visible(SupplyNode n,SysUser u){return u.getRole()!=Role.NODE_MANAGER||u.getManagedNodes().stream().anyMatch(x->x.getId().equals(n.getId()));}
 private Map<String,Object> taskView(TransportTask t,SimulationControl c){
  var r=t.getRoad();var path=road(r);String status=t.getStatus();
  return m("id",t.getId(),"code",t.getCode(),"orderNo",t.getOrderNo(),"vehicleId",t.getVehicle().getId(),"vehicleCode",t.getVehicle().getPlateNumber(),"vehicleType","粮食运输车",
   "sourceNodeId",r.getSourceNode().getId(),"sourceNodeName",r.getSourceNode().getName(),"targetNodeId",r.getTargetNode().getId(),"targetNodeName",r.getTargetNode().getName(),
   "sourceRegion",r.getSourceNode().getRegion(),"targetRegion",r.getTargetNode().getRegion(),"roadCode",r.getCode(),"grainType",t.getGrainType(),"quantity",t.getQuantity(),"status",status,
   "progress",t.getProgress(),"speedKmh",status.equals("IN_TRANSIT")&&c.isPlaying()?t.getSpeedKmh():0,"longitude",t.getLongitude(),"latitude",t.getLatitude(),"bearing",t.getBearing(),
   "positionAt",t.getPositionAt(),"eta",t.getEta(),"exceptionType",t.getExceptionType(),"signedOff",t.isSignedOff(),"businessDate",t.getBusinessDate(),"currentRun",t.isCurrentRun(),
   "dataSource","SIMULATED","positionSource","后端道路运输仿真","roadLength",r.getDistanceMeters(),"geometryLength",path.cumulative()[path.cumulative().length-1]);
 }

 @Transactional(readOnly=true)
 public Map<String,Object> snapshot(String period,String region,String grain,LocalDate start,LocalDate end){
  if(!Set.of("today","week").contains(period))throw new IllegalArgumentException("时间范围无效");
  if(region!=null&&region.length()>30||grain!=null&&grain.length()>20)throw new IllegalArgumentException("筛选项无效");
  LocalDate finish=end==null?LocalDate.now():end,begin=start==null?(period.equals("today")?finish:finish.minusDays(6)):start;
  if(begin.isAfter(finish)||Duration.between(begin.atStartOfDay(),finish.atStartOfDay()).toDays()>31)throw new IllegalArgumentException("查询范围为1至32天");
  var c=controls.findById("WUHAN").orElseThrow(()->new IllegalStateException("道路仿真尚未初始化"));var user=users.requireCurrentUser();
  var permitted=tasks.findAll().stream().filter(t->visible(t.getRoad().getSourceNode(),user)||visible(t.getRoad().getTargetNode(),user)).toList();
  var filtered=permitted.stream().filter(t->!t.getBusinessDate().isBefore(begin)&&!t.getBusinessDate().isAfter(finish))
   .filter(t->region==null||region.isBlank()||t.getRoad().getSourceNode().getRegion().equals(region)||t.getRoad().getTargetNode().getRegion().equals(region))
   .filter(t->grain==null||grain.isBlank()||grain.equals(t.getGrainType())).toList();
  var active=filtered.stream().filter(TransportTask::isCurrentRun).toList();
  long completed=filtered.stream().filter(t->t.getStatus().equals("COMPLETED")).count(),arrived=filtered.stream().filter(t->Set.of("UNLOADING","COMPLETED").contains(t.getStatus())).count(),signed=filtered.stream().filter(TransportTask::isSignedOff).count();
  double quantity=filtered.stream().filter(t->t.getStatus().equals("COMPLETED")).mapToDouble(TransportTask::getQuantity).sum();
  var allNodes=nodes.findAll().stream().filter(n->visible(n,user)).toList();
  Map<Long,Double> stock=new HashMap<>();
  for(var b:warehouseBalances.findAll())stock.merge(b.getRoom().getWarehouse().getId(),b.getQuantity().doubleValue(),Double::sum);
  var nodeViews=allNodes.stream().map(n->m("id",n.getId(),"name",n.getName(),"code",n.getCode(),"type",n.getType(),"region",n.getRegion(),
   "longitude",n.getLongitude(),"latitude",n.getLatitude(),"stockTons",stock.getOrDefault(n.getId(),0d),"stockSource","仓储ERP","status",n.getStatus(),
   "taskCount",active.stream().filter(t->t.getRoad().getSourceNode().getId().equals(n.getId())||t.getRoad().getTargetNode().getId().equals(n.getId())).count(),
   "dataSource",n.getCode().startsWith("WH-")||n.getCode().startsWith("PR-")||n.getCode().startsWith("DS-")?"SIMULATED":"UNVERIFIED")).toList();
  Set<Long> roadIds=new HashSet<>();active.forEach(t->roadIds.add(t.getRoad().getId()));
  var roadViews=roads.findAll().stream().filter(r->roadIds.contains(r.getId())).map(r->{var rr=road(r);return m("id",r.getId(),"code",r.getCode(),"name",r.getName(),"sourceNodeId",r.getSourceNode().getId(),"targetNodeId",r.getTargetNode().getId(),"coordinates",rr.coordinates(),"cumulative",rr.cumulative(),"lengthMeters",r.getDistanceMeters(),"dataSource",r.getDataSource());}).toList();
  List<Map<String,Object>> trend=new ArrayList<>();for(LocalDate day=begin;!day.isAfter(finish);day=day.plusDays(1)){LocalDate d=day;var rows=filtered.stream().filter(t->t.getBusinessDate().equals(d)).toList();trend.add(m("date",day,"tasks",rows.size(),"quantity",rows.stream().filter(t->t.getStatus().equals("COMPLETED")).mapToDouble(TransportTask::getQuantity).sum()));}
  Map<String,Double> ranking=new HashMap<>();filtered.stream().filter(t->t.getStatus().equals("COMPLETED")).forEach(t->ranking.merge(t.getRoad().getTargetNode().getRegion(),t.getQuantity(),Double::sum));
  var ranks=ranking.entrySet().stream().sorted(Map.Entry.<String,Double>comparingByValue().reversed()).map(e->m("region",e.getKey(),"quantity",e.getValue())).toList();
  List<Map<String,Object>> statusCounts=new ArrayList<>();for(String v:List.of("WAIT_DISPATCH","WAIT_LOADING","IN_TRANSIT","UNLOADING","COMPLETED","EXCEPTION"))statusCounts.add(m("status",v,"count",active.stream().filter(t->t.getStatus().equals(v)).count()));
  var alarms=active.stream().filter(t->t.getStatus().equals("EXCEPTION")).map(t->m("id",t.getId(),"code",t.getCode(),"vehicle",t.getVehicle().getPlateNumber(),"type",t.getExceptionType(),"dataSource","SIMULATED")).toList();
  List<Map<String,Object>> regional=new ArrayList<>();
  for(String area:List.of("江岸区","江汉区","硚口区","汉阳区","武昌区","青山区","洪山区","东西湖区","汉南区","蔡甸区","江夏区","黄陂区","新洲区")){
   double areaStock=nodeViews.stream().filter(n->area.equals(n.get("region"))).mapToDouble(n->((Number)n.get("stockTons")).doubleValue()).sum();
   double inbound=active.stream().filter(t->area.equals(t.getRoad().getTargetNode().getRegion())&&!t.getStatus().equals("COMPLETED")).mapToDouble(TransportTask::getQuantity).sum();
   long risk=active.stream().filter(t->t.getStatus().equals("EXCEPTION")&&(area.equals(t.getRoad().getSourceNode().getRegion())||area.equals(t.getRoad().getTargetNode().getRegion()))).count();
   regional.add(m("region",area,"stockTons",areaStock,"plannedInboundTons",inbound,"transportRisks",risk));
  }
  return m("serverTime",Instant.now(),"positionIntervalMs",2000,"coordinateSystem","WGS84","dataSource","SIMULATED","sourceLabel","后端道路仿真 · 非实时GPS","gpsIntegration","NOT_CONFIGURED",
   "playing",c.isPlaying(),"timeScale",c.getTimeScale(),"looping",true,"canControl",user.getRole()==Role.ADMIN||user.getRole()==Role.DISPATCHER,
   "nodes",nodeViews,"roads",roadViews,"tasks",active.stream().sorted(Comparator.comparing(TransportTask::getCode)).map(t->taskView(t,c)).toList(),"alarms",alarms,
   "summary",m("orders",filtered.size(),"tasks",filtered.size(),"inTransit",active.stream().filter(t->t.getStatus().equals("IN_TRANSIT")).count(),"completed",completed,"quantity",quantity,
    "warehouses",allNodes.stream().filter(n->n.getType()==NodeType.WAREHOUSE).count(),"distributionNodes",allNodes.stream().filter(n->n.getType()==NodeType.DISTRIBUTION).count(),"exceptions",alarms.size(),
    "orderRate",filtered.isEmpty()?0:completed*100d/filtered.size(),"transportRate",filtered.isEmpty()?0:arrived*100d/filtered.size(),"signRate",filtered.isEmpty()?0:signed*100d/filtered.size()),
   "regions",regional,"trend",trend,"ranking",ranks,"statuses",statusCounts,"start",begin,"end",finish);
 }
 @Transactional
 public Map<String,Object> action(String action,Double scale,Long taskId){
  var c=controls.locked().orElseThrow();Instant now=Instant.now();
  if(scale!=null){if(!Double.isFinite(scale)||scale<1||scale>60)throw new IllegalArgumentException("仿真倍速应为1至60");c.setTimeScale(scale);}
  var active=tasks.findByCurrentRunTrue();
  switch(action){
   case "START"->{c.setPlaying(true);for(var t:active)if(t.getStatus().equals("WAIT_DISPATCH")){t.setStatus("WAIT_LOADING");t.setPhaseSeconds(0);}}
   case "PAUSE"->c.setPlaying(false);
   case "RESUME"->c.setPlaying(true);
   case "RESET"->{for(var t:active){int i=Integer.parseInt(t.getCode().substring(5))-1;resetTask(t,i,c,now);}c.setPlaying(true);}
   case "COMPLETE"->{if(taskId==null)throw new IllegalArgumentException("请选择运输任务");var t=active.stream().filter(v->v.getId().equals(taskId)).findFirst().orElseThrow(()->new IllegalArgumentException("任务不存在"));t.setStatus("COMPLETED");t.setProgress(1);t.setSignedOff(true);t.setExceptionType(null);position(t,now,c);syncVehicle(t);}
   default->throw new IllegalArgumentException("不支持的仿真操作");
  }
  c.setLastTick(now);logs.log("运输仿真",action,"仅调整SIMULATED运输任务；倍率"+c.getTimeScale());return m("playing",c.isPlaying(),"timeScale",c.getTimeScale());
 }
}
