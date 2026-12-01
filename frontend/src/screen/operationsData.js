import {ref} from 'vue'
import axios from 'axios'
export const number=v=>Number(v||0).toLocaleString('zh-CN',{maximumFractionDigits:1})
export const stamp=v=>v?String(v).replace('T',' ').slice(0,16):'—'
export const activeAlert=a=>!['CLOSED','IGNORED'].includes(a.status)
export const waitingPlan=p=>['DRAFT','ADJUSTED'].includes(p.status)
export const gap=i=>Math.max(0,Number(i.safetyStock||0)-Number(i.availableStock||0))
export const palette=['#47d5e9','#efbd68','#ff7388','#54d8af','#829df2','#b68fe0']
export function useOperationData(){
 const data=ref({nodes:[],routes:[],alerts:[],plans:[],inventories:[],vehicles:[]})
 const loading=ref(false),error=ref(''),updated=ref(''),failed=ref([])
 let disposed=false
 const endpoints={nodes:'nodes',routes:'routes',alerts:'alerts',plans:'dispatch',inventories:'inventories',vehicles:'vehicles'}
 async function load(){
  if(loading.value||disposed)return
  const token=localStorage.getItem('grain_token')
  if(!token){data.value=Object.fromEntries(Object.keys(endpoints).map(k=>[k,[]]));error.value='请登录后查看业务数据';return}
  loading.value=true
  try{
   const keys=Object.keys(endpoints)
   const results=await Promise.allSettled(keys.map(k=>axios.get('/api/'+endpoints[k],{timeout:10000,headers:{Authorization:'Bearer '+token}}).then(r=>{
    if(r.data?.success===false||!Array.isArray(r.data?.data))throw Error('响应异常')
    return r.data.data
   })))
   if(disposed)return
   failed.value=keys.filter((k,i)=>results[i].status==='rejected')
   data.value=Object.fromEntries(keys.map((k,i)=>[k,results[i].status==='fulfilled'?results[i].value:[]]))
   error.value=failed.value.length?'部分业务数据暂不可用：'+failed.value.map(k=>({nodes:'节点',routes:'线路',alerts:'告警',plans:'调度',inventories:'库存',vehicles:'车辆'})[k]).join('、'):''
   updated.value=new Date().toLocaleTimeString('zh-CN',{hour12:false})
  }finally{loading.value=false}
 }
 return {data,loading,error,updated,failed,load,dispose:()=>{disposed=true}}
}
const axis={axisLabel:{color:'#92b4c6',fontSize:11},axisLine:{lineStyle:{color:'#265169'}},axisTick:{show:false},splitLine:{lineStyle:{color:'#163d51'}}}
export function bars(names,values,color=palette[0]){
 return {tooltip:{trigger:'axis',confine:true},grid:{left:108,right:42,top:16,bottom:22},xAxis:{...axis,type:'value',minInterval:1},yAxis:{...axis,type:'category',inverse:true,data:names,axisLabel:{color:'#a6c6d6',fontSize:10,width:95,lineHeight:11,overflow:'truncate',formatter:v=>{const parts=String(v).split(' · ');return parts.length>1?(parts[0].length>8?parts[0].slice(0,8)+'…':parts[0])+'\n'+parts[1]:v}},splitLine:{show:false}},series:[{type:'bar',barMaxWidth:12,label:{show:true,position:'right',color:'#d6edf7',formatter:p=>number(p.value)},data:values.map((value,i)=>({value,itemStyle:{color:Array.isArray(color)?color[i%color.length]:color,borderRadius:[0,4,4,0]}}))}]}
}
export function donut(rows){
 return {color:palette,tooltip:{trigger:'item',confine:true},legend:{orient:'vertical',right:3,top:'middle',textStyle:{color:'#a6c6d6',fontSize:11},itemWidth:7,itemHeight:7,itemGap:12,formatter:name=>name+'  '+(rows.find(r=>r.name===name)?.value||0)},series:[{type:'pie',radius:['48%','70%'],center:['30%','50%'],avoidLabelOverlap:true,label:{show:false},emptyCircleStyle:{color:'#16394b'},data:rows}]}
}
export function trend(records,timeField){
 const dates=Array.from({length:7},(_,i)=>{const d=new Date();d.setDate(d.getDate()-6+i);return [d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-')})
 return {tooltip:{trigger:'axis',confine:true},grid:{left:36,right:15,top:24,bottom:25},xAxis:{...axis,type:'category',data:dates.map(d=>d.slice(5)),boundaryGap:false},yAxis:{...axis,type:'value',minInterval:1},series:[{name:'新增记录',type:'line',smooth:false,symbolSize:5,lineStyle:{color:palette[0],width:2},itemStyle:{color:palette[0]},areaStyle:{color:'#36c8e522'},data:dates.map(d=>records.filter(r=>String(r[timeField]||'').startsWith(d)).length)}]}
}
export function planRouteCodes(plan,routes){
 if(!plan)return []
 // The stored routePath alternates node names and route names, separated by arrows.
 const parts=String(plan.routePath||'').split(/\s*(?:→|->)\s*/)
 return routes.filter(r=>parts.includes(r.name)||parts.includes(r.code)).map(r=>r.code)
}
export function affectedNodes(alerts,routes){
 return [...new Set(alerts.flatMap(a=>a.nodeId?[a.nodeId]:routes.filter(r=>String(r.id)===String(a.routeId)).flatMap(r=>[r.startNodeId,r.endNodeId])).filter(Boolean))]
}
export function makeMapSnapshot(data,cached,alerts){
 const sums=new Map()
 for(const inv of data.inventories)sums.set(String(inv.nodeId),(sums.get(String(inv.nodeId))||0)+Number(inv.availableStock||0))
 const nodes=data.nodes.map(n=>({...n,stockTons:sums.get(String(n.id))||0}))
 const roads=cached.features.filter(f=>data.routes.some(r=>r.code===f.properties.routeCode)).map(f=>({code:f.properties.routeCode,name:f.properties.name,coordinates:f.geometry.coordinates}))
 const regions=[...new Set(nodes.map(n=>n.region).filter(Boolean))].map(region=>({region,transportRisks:alerts.filter(a=>affectedNodes([a],data.routes).some(id=>nodes.some(n=>n.region===region&&String(n.id)===String(id)))).length}))
 return {nodes,roads,regions,tasks:[],playing:false}
}
