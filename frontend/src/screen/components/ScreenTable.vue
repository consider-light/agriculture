<template>
<div ref="viewport" class="sk-table__wrap" tabindex="0" :aria-label="label" @mouseenter="hover=true" @mouseleave="hover=false" @focusin="focused=true" @focusout="focused=false" @wheel.passive="hold(4000)" @touchstart.passive="hold(6000)">
<table class="sk-table" :class="{'sk-table--center':center}"><thead><tr><th v-for="c in columns" :key="c.prop" :style="{width:c.width}">{{c.label}}</th></tr></thead>
<tbody><tr v-for="(row,i) in rows" :key="row.id??i" :class="{'is-selected':selectedId!=null&&String(row.id)===String(selectedId)}"><td v-for="c in columns" :key="c.prop"><slot :name="c.prop" :row="row" :value="row[c.prop]" :index="i">{{format(row[c.prop])}}</slot></td></tr></tbody></table>
<div v-if="!rows.length" class="sk-empty">暂无记录</div>
</div>
</template>
<script setup>
import {ref,inject,onMounted,onBeforeUnmount} from 'vue'
const props=defineProps({columns:{type:Array,default:()=>[]},rows:{type:Array,default:()=>[]},center:Boolean,autoScroll:Boolean,selectedId:[Number,String],label:{type:String,default:'数据列表'}})
const viewport=ref(),hover=ref(false),focused=ref(false),enabled=inject('screenAutoScroll',ref(true))
let raf,last=0,direction=1,holdUntil=0,reduced,carry=0
function hold(ms){holdUntil=performance.now()+ms}
function frame(time){
 const el=viewport.value
 if(el&&props.autoScroll&&enabled.value&&!hover.value&&!focused.value&&!document.hidden&&!reduced.matches&&time>holdUntil){
  const end=el.scrollHeight-el.clientHeight
  if(end>2){carry+=Math.min(time-last,50)*.024;const step=Math.floor(carry);carry-=step;el.scrollTop+=step*direction;if(el.scrollTop>=end-1){direction=-1;holdUntil=time+1400}else if(el.scrollTop<=0){direction=1;holdUntil=time+1400}}
 }
 last=time;raf=requestAnimationFrame(frame)
}
onMounted(()=>{reduced=matchMedia('(prefers-reduced-motion: reduce)');raf=requestAnimationFrame(frame)})
onBeforeUnmount(()=>cancelAnimationFrame(raf))
function format(v){return v==null||v===''?'—':typeof v==='number'?v.toLocaleString('zh-CN'):v}
</script>
