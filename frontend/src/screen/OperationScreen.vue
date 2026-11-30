<template>
<ScreenShell :subtitle="copy" :active="'/screen/'+mode" :kpi-count="4">
<template #kpis><KpiTile v-for="m in metrics" :key="m.label" :label="m.label" :value="m.value" :unit="m.unit" :icon="m.icon" :tone="m.tone" :animate="false"/></template>
<section class="operation-grid">
 <ScreenPanel :title="mode==='alerts'?'风险等级分布':'区域可用库存'" class="side-chart"><BaseChart :option="mode==='alerts'?riskChart:stockChart"/><div class="chart-caption">{{mode==='alerts'?'按当前待处理告警统计':'单位：吨 · 当前库存汇总'}}</div></ScreenPanel>
 <ScreenPanel title="武汉市供应链网络" class="hero-map" body-class="sk-panel__body--flush"><DarkMap :nodes="D.nodes.value" :routes="D.routes.value" :alerts="openAlerts" :highlight-routes="highlightRoutes"/><span v-if="!D.nodes.value.length" class="map-empty">暂无节点数据</span></ScreenPanel>
 <ScreenPanel v-if="mode==='overview'" title="待处理告警" class="side-list" extra="全部" @more="$router.push('/screen/alerts')">
  <ScreenTable :columns="compactAlertColumns" :rows="openAlerts" auto-scroll label="待处理告警滚动列表">
   <template #nodeName="{row}"><RouterLink :to="{path:'/screen/alerts',query:{id:row.id}}">{{row.nodeName||row.routeName||'区域告警'}}</RouterLink><small class="cell-muted">{{LABEL.riskType[row.riskType]||row.riskType}}</small></template>
   <template #level="{row}"><span class="sk-tag" :class="'sk-tag--'+TONE[row.level]">{{LABEL.level[row.level]||row.level}}</span></template>
  </ScreenTable>
 </ScreenPanel>
 <ScreenPanel v-else :title="mode==='alerts'?'告警详情':'建议详情'" class="detail-panel">
  <template v-if="current">
   <div class="detail-heading"><span class="sk-tag" :class="'sk-tag--'+(TONE[current.level]||'blue')">{{mode==='alerts'?(LABEL.level[current.level]||current.level):(LABEL.planStatus[current.status]||current.status)}}</span><span>{{current.code}}</span></div>
   <h2>{{mode==='alerts'?(current.nodeName||current.routeName||'区域告警'):current.sourceNodeName}}</h2>
   <template v-if="mode==='alerts'"><dl class="simple-details"><div><dt>类型</dt><dd>{{LABEL.riskType[current.riskType]||current.riskType}}</dd></div><div><dt>状态</dt><dd>{{LABEL.alertStatus[current.status]||current.status}}</dd></div><div><dt>时间</dt><dd>{{time(current.alarmTime)}}</dd></div></dl><p class="detail-text">{{current.detail||'—'}}</p><h4>处置建议</h4><p class="detail-text">{{current.suggestion||'查看关联规则与处置记录。'}}</p></template>
   <template v-else><p class="destination">→ {{current.targetNodeName}}</p><dl class="simple-details"><div><dt>粮食品种</dt><dd>{{current.grainType}}</dd></div><div><dt>建议数量</dt><dd>{{number(current.suggestedQuantity)}} 吨</dd></div><div><dt>参考路线</dt><dd>{{current.routePath||'—'}}</dd></div><div><dt>推荐理由</dt><dd>{{current.reason||current.recommendReason||'查看方案详情'}}</dd></div></dl></template>
   <RouterLink class="screen-action" :to="mode==='alerts'?'/alerts':'/dispatch'">{{mode==='alerts'?'进入告警处理':'查看与确认建议'}} ↗</RouterLink>
  </template><div v-else class="sk-empty">{{mode==='alerts'?'暂无告警':'暂无调度建议'}}</div>
 </ScreenPanel>
</section>
<section v-if="mode==='overview'" class="operation-bottom">
 <ScreenPanel title="库存台账"><ScreenTable :columns="inventoryColumns" :rows="inventoryRows" auto-scroll label="库存台账滚动列表"/></ScreenPanel>
 <ScreenPanel title="线路与车辆" extra="数据维护" @more="$router.push('/basic-data')"><div class="inline-stats"><span>正常线路 <b>{{normalRoutes}}</b></span><span>可用车辆 <b>{{availableVehicles}}</b></span><span>在途车辆 <b>{{inTransit}}</b></span></div><ScreenTable :columns="routeColumns" :rows="D.routes.value" auto-scroll label="运输线路滚动列表"><template #status="{row}"><span class="sk-tag" :class="'sk-tag--'+routeTone(row.status)">{{LABEL.routeStatus[row.status]||row.status}}</span></template></ScreenTable></ScreenPanel>
</section>
<ScreenPanel v-else :title="mode==='alerts'?'风险告警列表':'调度建议列表'" class="record-panel">
 <template #head-extra><div class="screen-filters"><label v-if="mode==='alerts'">等级 <select v-model="level" aria-label="筛选风险等级"><option value="">全部等级</option><option v-for="(label,key) in LABEL.levelFull" :value="key" :key="key">{{label}}</option></select></label><label>状态 <select v-model="status" aria-label="筛选状态"><option value="">全部状态</option><option v-for="(label,key) in (mode==='alerts'?LABEL.alertStatus:LABEL.planStatus)" :key="key" :value="key">{{label}}</option></select></label></div></template>
 <ScreenTable :columns="mode==='alerts'?alertColumns:planColumns" :rows="filtered" auto-scroll :selected-id="current?.id" :label="copy+'列表'">
  <template #code="{row}"><button class="row-link" @click="selectedId=row.id">{{row.code||'查看详情'}}</button></template>
  <template #riskType="{row}">{{LABEL.riskType[row.riskType]||row.riskType}}</template>
  <template #level="{row}"><span class="sk-tag" :class="'sk-tag--'+TONE[row.level]">{{LABEL.level[row.level]||row.level}}</span></template>
  <template #status="{row}">{{(mode==='alerts'?LABEL.alertStatus:LABEL.planStatus)[row.status]||row.status}}</template>
  <template #alarmTime="{row}">{{time(row.alarmTime)}}</template>
 </ScreenTable>
</ScreenPanel>
</ScreenShell>
</template>
<script setup>
import {computed,onMounted,onBeforeUnmount,provide,ref,watch} from 'vue'
import {useRoute} from 'vue-router'
import ScreenShell from './components/ScreenShell.vue'
import ScreenPanel from './components/ScreenPanel.vue'
import ScreenTable from './components/ScreenTable.vue'
import KpiTile from './components/KpiTile.vue'
import BaseChart from './components/BaseChart.vue'
import DarkMap from './components/DarkMap.vue'
import {useScreenData,loadScreenData,LABEL,TONE} from './useScreenData'
const props=defineProps({mode:{type:String,default:'overview'}})
const D=useScreenData(),route=useRoute(),autoScroll=ref(true)
provide('screenAutoScroll',autoScroll)
const level=ref(''),status=ref(''),selectedId=ref(route.query.id||null)
const copy=computed(()=>({overview:'运行总览 · 库存、线路与风险',alerts:'风险预警 · 发现、研判与处置',dispatch:'调度建议 · 库存、路径与人工确认'})[props.mode])
let refreshTimer
onMounted(()=>{loadScreenData();refreshTimer=setInterval(()=>{if(!document.hidden)loadScreenData(true)},60000)})
onBeforeUnmount(()=>clearInterval(refreshTimer))
watch(()=>route.query.id,id=>selectedId.value=id||null)
const openAlerts=computed(()=>D.alerts.value.filter(a=>!['CLOSED','IGNORED'].includes(a.status)))
const normalRoutes=computed(()=>D.routes.value.filter(r=>r.status==='NORMAL').length)
const availableVehicles=computed(()=>D.vehicles.value.filter(r=>r.status==='AVAILABLE').length)
const inTransit=computed(()=>D.vehicles.value.filter(r=>r.status==='IN_TRANSIT').length)
const availableStock=computed(()=>D.inventories.value.reduce((s,i)=>s+Number(i.availableStock||0),0))
const metrics=computed(()=>[
 {label:'供应链节点',value:D.nodes.value.length,unit:'个',icon:'OfficeBuilding',tone:'blue'},
 {label:'可用库存',value:availableStock.value,unit:'吨',icon:'Box',tone:'green'},
 {label:'待处理告警',value:openAlerts.value.length,unit:'条',icon:'Bell',tone:'red'},
 props.mode==='dispatch'?{label:'调度建议',value:D.plans.value.length,unit:'条',icon:'Guide',tone:'gold'}:{label:'正常线路',value:normalRoutes.value,unit:'条',icon:'Position',tone:'gold'}
])
const filtered=computed(()=>(props.mode==='dispatch'?D.plans.value:D.alerts.value).filter(r=>(!status.value||r.status===status.value)&&(!level.value||r.level===level.value)))
const current=computed(()=>filtered.value.find(r=>String(r.id)===String(selectedId.value))||filtered.value[0]||null)
const highlightRoutes=computed(()=>props.mode==='dispatch'&&current.value?D.routes.value.filter(r=>String(r.startNodeId)===String(current.value.sourceNodeId)&&String(r.endNodeId)===String(current.value.targetNodeId)).map(r=>r.id):[])
const inventoryRows=computed(()=>D.inventories.value.map(i=>({...i,nodeName:i.nodeName||D.nodes.value.find(n=>String(n.id)===String(i.nodeId))?.name||'—'})))
const inventoryColumns=[{prop:'nodeName',label:'节点'},{prop:'grainType',label:'品种',width:'15%'},{prop:'availableStock',label:'可用库存（吨）',width:'24%'},{prop:'safetyStock',label:'安全库存（吨）',width:'24%'}]
const routeColumns=[{prop:'name',label:'线路'},{prop:'distanceKm',label:'距离 / km',width:'20%'},{prop:'status',label:'状态',width:'22%'}]
const compactAlertColumns=[{prop:'nodeName',label:'影响节点',width:'70%'},{prop:'level',label:'等级',width:'30%'}]
const alertColumns=[{prop:'code',label:'告警编号',width:'18%'},{prop:'nodeName',label:'影响节点',width:'22%'},{prop:'riskType',label:'类型',width:'16%'},{prop:'level',label:'等级',width:'10%'},{prop:'status',label:'状态',width:'12%'},{prop:'alarmTime',label:'时间',width:'22%'}]
const planColumns=[{prop:'code',label:'方案编号',width:'20%'},{prop:'sourceNodeName',label:'起运节点',width:'23%'},{prop:'targetNodeName',label:'目标节点',width:'23%'},{prop:'grainType',label:'品种',width:'10%'},{prop:'suggestedQuantity',label:'数量 / 吨',width:'12%'},{prop:'status',label:'状态',width:'12%'}]
const number=n=>Number(n||0).toLocaleString('zh-CN'),time=v=>v?String(v).replace('T',' ').slice(0,19):'—',routeTone=s=>({NORMAL:'green',CONGESTED:'gold',CLOSED:'red'})[s]||'blue'
const stockChart=computed(()=>{
 const sums=new Map()
 for(const i of D.inventories.value){const region=D.nodes.value.find(n=>String(n.id)===String(i.nodeId))?.region||'其他';sums.set(region,(sums.get(region)||0)+Number(i.availableStock||0))}
 const rows=[...sums.entries()].sort((a,b)=>b[1]-a[1]).slice(0,7)
 return bar(rows.map(r=>r[0]),rows.map(r=>r[1]),'#32c6bb')
})
const riskChart=computed(()=>{const ls=['CRITICAL','HIGH','MEDIUM','LOW'];return bar(ls.map(l=>LABEL.levelFull[l]),ls.map(l=>openAlerts.value.filter(a=>a.level===l).length),['#fa7185','#f4a66d','#edcf76','#55b7e8'])})
function bar(names,values,color){return {tooltip:{trigger:'axis',confine:true},grid:{left:82,right:22,top:20,bottom:20},xAxis:{type:'value',minInterval:1,axisLabel:{color:'#7898af',fontSize:10},splitLine:{lineStyle:{color:'#153448'}}},yAxis:{type:'category',inverse:true,data:names,axisLabel:{color:'#a4bdce',fontSize:12},axisTick:{show:false},axisLine:{show:false}},series:[{type:'bar',barMaxWidth:12,data:values.map((value,i)=>({value,itemStyle:{color:Array.isArray(color)?color[i]:color,borderRadius:[0,3,3,0]}}))}]}}
</script>
