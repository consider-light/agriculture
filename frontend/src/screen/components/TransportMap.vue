<template>
<div class="transport-map">
 <div ref="el" class="transport-map-canvas" :aria-label="business ? '武汉市业务节点与道路地图' : '武汉市真实行政边界、道路与仿真运输车辆'"></div>
 <div class="map-status" :class="{warn:mapWarning}"><i></i>{{mapWarning||'武汉道路底图'}}</div>
 <div class="map-tools"><button aria-label="放大地图" @click="map?.zoomIn()">＋</button><button aria-label="缩小地图" @click="map?.zoomOut()">−</button><button aria-label="复位武汉视野" @click="reset">⌖</button></div>
 <div class="north">N<span>↑</span></div>
 <div class="map-legend"><span><i class="legend-node"></i>仓储节点</span><span v-if="!business"><i class="legend-truck"></i>仿真车辆</span><span><i class="legend-risk"></i>{{business?'待处置风险节点':'异常'}}</span><span v-if="business&&highlightRoadCodes.length"><i style="background:#ffe294"></i>选中路径</span><span><b></b>{{business?'已有道路缓存':mode==='roads'?'道路路线':'运输流向 · 非行驶路线'}}</span></div>
 <div v-if="fatal" class="map-fatal">{{fatal}}</div>
</div>
</template>
<script setup>
import {ref,onMounted,onBeforeUnmount,watch} from 'vue'
import * as maplibregl from 'maplibre-gl'
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url'
maplibregl.setWorkerUrl(workerUrl)
import 'maplibre-gl/dist/maplibre-gl.css'
const props=defineProps({snapshot:Object,selectedId:[Number,String],mode:{type:String,default:'roads'},region:String,layers:Object,business:Boolean,focusNodeId:[Number,String],riskNodeIds:{type:Array,default:()=>[]},highlightRoadCodes:{type:Array,default:()=>[]}})
const mapAttribution='<a href="https://openfreemap.org/" target="_blank" rel="noopener" title="OpenFreeMap">开放底图</a> · <a href="https://openmaptiles.org/" target="_blank" rel="noopener" title="OpenMapTiles">开放瓦片</a> · © <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener" title="OpenStreetMap">开放街图贡献者</a> · <a href="https://geo.datav.aliyun.com/" target="_blank" rel="noopener" title="DataV">行政区划</a>'
const emit=defineEmits(['select-task','select-node','select-region','map-state'])
const el=ref(),mapWarning=ref(''),fatal=ref('')
let attributionObserver;
let map,ready=false,disposed=false,raf,observer,lastFrame=0,serverOffset=0,roadSignature='',regionSignature='',districts,boundary,mask
const empty=()=>({type:'FeatureCollection',features:[]})
const fc=features=>({type:'FeatureCollection',features})
const point=(coordinates,properties)=>({type:'Feature',geometry:{type:'Point',coordinates},properties})
function icon(kind,color){
 const canvas=document.createElement('canvas');canvas.width=64;canvas.height=64
 const c=canvas.getContext('2d');c.lineJoin='round';c.strokeStyle='#d7f7ff';c.lineWidth=2;c.fillStyle=color
 if(kind==='truck'){c.shadowColor=color;c.shadowBlur=9;c.fillRect(21,17,22,33);c.fillStyle='#e4fcff';c.fillRect(24,12,16,12);c.fillStyle='#0a2b39';c.fillRect(25,14,14,6);c.fillStyle='#0a1522';c.fillRect(17,23,5,10);c.fillRect(42,23,5,10);c.fillRect(17,43,5,10);c.fillRect(42,43,5,10)}
 else if(kind==='warehouse'){c.beginPath();c.moveTo(9,29);c.lineTo(32,10);c.lineTo(55,29);c.closePath();c.fill();c.stroke();c.fillRect(15,29,34,24);c.strokeRect(15,29,34,24);c.fillStyle='#092738';c.fillRect(25,37,14,16)}
 else if(kind==='factory'){c.fillRect(12,28,41,26);c.fillRect(42,9,8,25);c.beginPath();c.moveTo(12,29);c.lineTo(25,17);c.lineTo(25,29);c.lineTo(38,18);c.lineTo(38,29);c.closePath();c.fill();c.stroke();c.fillStyle='#0a2d39';for(let i=0;i<3;i++)c.fillRect(19+i*10,37,5,8)}
 else{c.fillRect(13,22,38,31);c.strokeRect(13,22,38,31);c.beginPath();c.moveTo(13,22);c.lineTo(32,10);c.lineTo(51,22);c.stroke();c.fillStyle='#0a2d39';c.fillRect(29,23,6,30);c.fillRect(14,35,36,4)}
 return c.getImageData(0,0,64,64)
}
function featureBounds(data){
 const pts=[];function walk(v){if(typeof v[0]==='number'){pts.push(v);return}v.forEach(walk)}
 data.features.forEach(f=>walk(f.geometry.coordinates))
 return [[Math.min(...pts.map(p=>p[0])),Math.min(...pts.map(p=>p[1]))],[Math.max(...pts.map(p=>p[0])),Math.max(...pts.map(p=>p[1]))]]
}
function reset(){if(map&&boundary)map.fitBounds(featureBounds(boundary),{padding:map.getContainer().clientHeight<360?{top:10,bottom:25,left:15,right:15}:{top:20,bottom:35,left:20,right:20},duration:700,maxZoom:9})}
function source(id,data){const s=map?.getSource(id);if(s)s.setData(data)}
function routeFeature(r){
 let coordinates=r.coordinates
 if(props.mode==='flow'){
  const a=coordinates[0],b=coordinates[coordinates.length-1],mx=(a[0]+b[0])/2-(b[1]-a[1])*.2,my=(a[1]+b[1])/2+(b[0]-a[0])*.2
  coordinates=Array.from({length:65},(_,i)=>{const t=i/64,u=1-t;return [u*u*a[0]+2*u*t*mx+t*t*b[0],u*u*a[1]+2*u*t*my+t*t*b[1]]})
 }
 return {type:'Feature',geometry:{type:'LineString',coordinates},properties:{code:r.code,name:r.name}}
}
function interpolate(t,snap){
 const road=snap.roads?.find(r=>r.code===t.roadCode);if(!road)return [t.longitude,t.latitude,t.bearing]
 let p=t.progress
 if(snap.playing&&t.status==='IN_TRANSIT'){
  const dt=Math.min(3,Math.max(0,(Date.now()-serverOffset-Date.parse(t.positionAt))/1000))
  p=Math.min(1,p+t.speedKmh/3.6*snap.timeScale*dt/road.lengthMeters)
 }
 const sums=road.cumulative,coords=road.coordinates,target=p*sums[sums.length-1]
 let lo=1,hi=sums.length-1;while(lo<hi){let mid=(lo+hi)>>1;if(sums[mid]<target)lo=mid+1;else hi=mid}
 const i=lo,a=coords[i-1],b=coords[i],part=sums[i]-sums[i-1],ratio=part>0?(target-sums[i-1])/part:0
 const rad=Math.PI/180,d=(b[0]-a[0])*rad,y=Math.sin(d)*Math.cos(b[1]*rad),x=Math.cos(a[1]*rad)*Math.sin(b[1]*rad)-Math.sin(a[1]*rad)*Math.cos(b[1]*rad)*Math.cos(d)
 return [a[0]+(b[0]-a[0])*ratio,a[1]+(b[1]-a[1])*ratio,(Math.atan2(y,x)/rad+360)%360]
}
function cars(){
 const snap=props.snapshot;if(!ready||!snap)return
 source('fleet',fc((snap.tasks||[]).map(t=>{const p=interpolate(t,snap);return point(p.slice(0,2),{taskId:t.id,vehicle:t.vehicleCode,bearing:p[2],icon:String(t.id)===String(props.selectedId)?'truck-selected':t.status==='EXCEPTION'?'truck-red':'truck-green'})})))
}
function frame(now){if(disposed)return;if(ready&&now-lastFrame>33&&!document.hidden){cars();lastFrame=now}raf=requestAnimationFrame(frame)}
function visibility(){
 if(!ready)return;const rules={nodes:props.layers?.nodes!==false,labels:props.layers?.nodes!==false,vehicles:props.layers?.vehicles!==false&&props.mode==='roads','road-glow':props.layers?.routes!==false,'road-lines':props.layers?.routes!==false,'selected-road':props.layers?.routes!==false,'district-lines':props.layers?.boundary!==false,'city-outline':props.layers?.boundary!==false}
 Object.entries(rules).forEach(([id,visible])=>map.getLayer(id)&&map.setLayoutProperty(id,'visibility',visible?'visible':'none'))
}
function sync(){
 if(!ready)return
 const snap=props.snapshot||{};serverOffset=snap.serverTime?Date.now()-Date.parse(snap.serverTime):0
 const roads=snap.roads||[],signature=props.mode+':'+roads.map(r=>r.code).join(',')
 if(signature!==roadSignature){source('road-data',fc(roads.map(routeFeature)));roadSignature=signature}
 source('node-data',fc((snap.nodes||[]).filter(n=>Number.isFinite(Number(n.longitude))&&Number.isFinite(Number(n.latitude))&&n.longitude!=null&&n.latitude!=null).map(n=>point([Number(n.longitude),Number(n.latitude)],{id:n.id,name:n.name,icon:n.type==='WAREHOUSE'?'warehouse':n.type==='PROCESSING'?'factory':n.type==='LOGISTICS'?'logistics':'distribution'}))))
 const regionRows=snap.regions||[],rs=JSON.stringify(regionRows);if(rs!==regionSignature){const idx=new Map(regionRows.map(r=>[r.region,r]));source('districts',fc(districts.features.map(f=>({...f,properties:{...f.properties,...(idx.get(f.properties.name)||{})}}))));regionSignature=rs}
 const selected=(snap.tasks||[]).find(t=>String(t.id)===String(props.selectedId))
 map.setFilter('selected-road',['==',['get','code'],selected?.roadCode||''])
 if(props.business)map.setFilter('selected-road',['in',['get','code'],['literal',props.highlightRoadCodes]])
 if(map.getLayer('business-risk'))map.setFilter('business-risk',['in',['get','id'],['literal',props.riskNodeIds.map(Number)]])
 map.setPaintProperty('district-fill','fill-color',['case',['==',['get','name'],props.region||''],'#34c2d8','#0d4b60'])
 cars();visibility()
}
function focus(id){const t=props.snapshot?.tasks?.find(t=>String(t.id)===String(id));if(t&&ready){const p=interpolate(t,props.snapshot);map.easeTo({center:p.slice(0,2),zoom:Math.max(map.getZoom(),10),duration:800})}}
function addOverlay(){
 if(disposed||ready)return
 for(const [name,type,color]of [['warehouse','warehouse','#4c9cde'],['factory','factory','#44d7d6'],['distribution','box','#99cdea'],['logistics','box','#f4cd70'],['truck-green','truck','#22dba1'],['truck-red','truck','#fb6674'],['truck-selected','truck','#f5d278']])map.addImage(name,icon(type,color),{pixelRatio:2})
 map.addSource('districts',{type:'geojson',data:districts})
 map.addLayer({id:'district-fill',type:'fill',source:'districts',paint:{'fill-color':'#0d4b60','fill-opacity':.18}})
 map.addLayer({id:'district-lines',type:'line',source:'districts',paint:{'line-color':'#46b8cf','line-width':.8,'line-opacity':.65}})
 map.addLayer({id:'regional-risk',type:'fill',source:'districts',paint:{'fill-color':['case',['>', ['coalesce',['get','transportRisks'],0],0],'#d89f5e','#155770'],'fill-opacity':['case',['>', ['coalesce',['get','transportRisks'],0],0],.16,.03]}})
 map.addSource('city',{type:'geojson',data:boundary});map.addLayer({id:'city-outline',type:'line',source:'city',paint:{'line-color':'#70dce4','line-width':1.5,'line-opacity':.85}})
 map.addSource('outside',{type:'geojson',data:mask});map.addLayer({id:'outside-mask',type:'fill',source:'outside',paint:{'fill-color':'#03131e','fill-opacity':.9}})
 map.addSource('road-data',{type:'geojson',data:empty()})
 map.addLayer({id:'road-glow',type:'line',source:'road-data',paint:{'line-color':'#42c9ec','line-width':7,'line-blur':5,'line-opacity':.3}})
 map.addLayer({id:'road-lines',type:'line',source:'road-data',layout:{'line-cap':'round','line-join':'round'},paint:{'line-color':'#42d9f4','line-width':2,'line-opacity':.8}})
 map.addLayer({id:'selected-road',type:'line',source:'road-data',filter:['==',['get','code'],''],paint:{'line-color':'#ffe294','line-width':4,'line-opacity':1}})
 map.addSource('node-data',{type:'geojson',data:empty()})
 map.addLayer({id:'business-risk',type:'circle',source:'node-data',filter:['in',['get','id'],['literal',[]]],paint:{'circle-radius':18,'circle-color':'#ff697b','circle-opacity':.22,'circle-stroke-color':'#ff8793','circle-stroke-width':2}})
 map.addLayer({id:'nodes',type:'symbol',source:'node-data',layout:{'icon-image':['get','icon'],'icon-size':.72,'icon-allow-overlap':true,'icon-ignore-placement':true}})
 map.addLayer({id:'labels',type:'symbol',source:'node-data',minzoom:9,layout:{'text-field':['get','name'],'text-font':['Noto Sans Regular'],'text-size':11,'text-offset':[1.5,0],'text-anchor':'left','text-max-width':12},paint:{'text-color':'#bddbe8','text-halo-color':'#06202d','text-halo-width':2}})
 const places=fc(districts.features.map(f=>point(f.properties.centroid||f.properties.center,{name:f.properties.name})))
 map.addSource('district-labels',{type:'geojson',data:places})
 map.addLayer({id:'district-names',type:'symbol',source:'district-labels',layout:{'text-field':['get','name'],'text-font':['Noto Sans Regular'],'text-size':11,'text-letter-spacing':.1},paint:{'text-color':'#8eb8c9','text-halo-color':'#082531','text-halo-width':1}})
 map.addSource('fleet',{type:'geojson',data:empty()})
 map.addLayer({id:'vehicles',type:'symbol',source:'fleet',layout:{'icon-image':['get','icon'],'icon-size':.82,'icon-rotate':['get','bearing'],'icon-rotation-alignment':'map','icon-allow-overlap':true,'icon-ignore-placement':true}})
 ready=true;sync();reset();emit('map-state',{ready:true})
 map.on('click',e=>{
  const f=map.queryRenderedFeatures(e.point,{layers:['vehicles','nodes','road-lines','district-fill']})
  const vehicle=f.find(x=>x.layer.id==='vehicles');if(vehicle){emit('select-task',Number(vehicle.properties.taskId));return}
  const node=f.find(x=>x.layer.id==='nodes');if(node){emit('select-node',Number(node.properties.id));return}
  const route=f.find(x=>x.layer.id==='road-lines');if(route){const t=props.snapshot?.tasks.find(t=>t.roadCode===route.properties.code&&t.status==='IN_TRANSIT')||props.snapshot?.tasks.find(t=>t.roadCode===route.properties.code);if(t)emit('select-task',t.id);return}
  const district=f.find(x=>x.layer.id==='district-fill');if(district)emit('select-region',district.properties.name)
 })
 for(const id of ['vehicles','nodes']){map.on('mouseenter',id,()=>map.getCanvas().style.cursor='pointer');map.on('mouseleave',id,()=>map.getCanvas().style.cursor='')}
}
onMounted(async()=>{
 try{
  const data=await Promise.all(['wuhan-districts.geojson','wuhan-boundary.geojson','wuhan-mask.geojson','openfreemap-dark.json'].map(p=>fetch('/maps/'+p).then(r=>{if(!r.ok)throw Error('地图静态文件加载失败');return r.json()})))
  if(disposed)return;[districts,boundary,mask]=data;const style=data[3]
  for(const source of Object.values(style.sources)){if(['vector','raster','raster-dem'].includes(source.type))source.attribution=mapAttribution}
  for(const layer of style.layers){
   if(layer.type==='background')layer.paint={'background-color':'#061e2a'}
   else if(layer.type==='fill'&&layer['source-layer']==='water')layer.paint={...layer.paint,'fill-color':'#075477'}
   else if(layer.type==='fill')layer.paint={...layer.paint,'fill-color':layer['source-layer']==='landcover'?'#0c3340':'#082839','fill-opacity':.6}
   else if(layer.type==='line'&&layer['source-layer']==='transportation')layer.paint={...layer.paint,'line-color':'#24546b','line-opacity':.65}
   else if(layer.type==='symbol'){
    if(!['water_name','transportation_name'].includes(layer['source-layer']))layer.layout={...layer.layout,visibility:'none'}
    else {layer.minzoom=10;layer.layout={...layer.layout,'text-field':['coalesce',['get','name:zh'],['get','name']]};layer.paint={...layer.paint,'text-color':'#6c9aae'}}
   }
  }
  map=new maplibregl.Map({container:el.value,style,center:[114.3,30.65],zoom:8,pitch:0,bearing:0,maxPitch:0,dragRotate:false,touchPitch:false,attributionControl:false,maxBounds:[[111.2,28.9],[117.8,32.2]],renderWorldCopies:false,antialias:true})
  map.touchZoomRotate.disableRotation()
  map.addControl(new maplibregl.AttributionControl({compact:true,customAttribution:mapAttribution}),'bottom-right')
  if(props.business){const attribution=map.getContainer().querySelector('.maplibregl-ctrl-attrib');if(attribution){attributionObserver=new ResizeObserver(()=>el.value?.parentElement?.style.setProperty('--map-attribution-height',attribution.getBoundingClientRect().height+'px'));attributionObserver.observe(attribution)}}
 map.on('style.load',addOverlay)
  let failures=0;map.on('error',e=>{if(++failures>=1){mapWarning.value='部分底图资源不可用 · 边界与道路缓存仍可用';emit('map-state',{ready,basemapWarning:true})}})
  observer=new ResizeObserver(()=>{map?.resize();if(ready&&!props.selectedId)reset()});observer.observe(el.value);if(!props.business)raf=requestAnimationFrame(frame)
 }catch(e){fatal.value=e.message;emit('map-state',{ready:false,error:e.message})}
})
watch(()=>props.snapshot,sync)
watch(()=>[props.mode,props.region,props.layers],sync,{deep:true})
watch(()=>props.selectedId,id=>{sync();focus(id)})
watch(()=>[props.riskNodeIds,props.highlightRoadCodes],sync,{deep:true})
watch(()=>props.focusNodeId,id=>{const n=props.snapshot?.nodes?.find(n=>String(n.id)===String(id));if(n&&ready&&n.longitude!=null&&n.latitude!=null)map.easeTo({center:[Number(n.longitude),Number(n.latitude)],zoom:10,duration:800})})
onBeforeUnmount(()=>{disposed=true;cancelAnimationFrame(raf);observer?.disconnect();attributionObserver?.disconnect();map?.remove();map=null})
defineExpose({reset,getMap:()=>map})
</script>
<style scoped>
.transport-map{position:relative;height:100%;min-height:340px;background:#051e2b;overflow:hidden}.transport-map-canvas{position:absolute;inset:0}.map-status{position:absolute;top:14px;left:15px;color:#7cb8c8;font-size:10px;pointer-events:none;background:#072431d9;padding:6px 9px;border:1px solid #164657}.map-status i{display:inline-block;width:5px;height:5px;border-radius:50%;background:#30d5c8;margin-right:7px}.map-status.warn{color:#e9b772}.map-tools{position:absolute;right:13px;top:48px;display:grid;gap:4px}.map-tools button{width:29px;height:29px;border:1px solid #2e647a;background:#092e3ee6;color:#b3e7ec;font-size:19px;cursor:pointer}.north{position:absolute;right:22px;top:13px;font-size:10px;color:#78b6c5}.north span{margin-left:3px;font-size:16px}.map-legend{position:absolute;left:13px;bottom:14px;display:flex;flex-wrap:wrap;gap:12px;background:#062532d9;padding:7px 9px;color:#90b5c5;font-size:9px;max-width:75%;border:1px solid #164356}.map-legend span{display:flex;align-items:center;gap:5px}.map-legend i{width:6px;height:6px;display:inline-block}.legend-node{background:#57a8df}.legend-truck{background:#28d19f}.legend-risk{background:#fa6b78}.map-legend b{width:14px;border-top:2px solid #4bd7f2}.map-fatal{position:absolute;inset:45% 12% auto;color:#efb282;background:#0c2e3b;padding:20px;text-align:center;font-size:13px}
:deep(.maplibregl-ctrl-attrib){background:#06202dc9!important;color:#7194a8!important;font-size:9px!important}:deep(.maplibregl-ctrl-attrib a){color:#8bb4c5!important}
</style>
