<template>
<header class="sk-header">
 <div class="sk-header__brand"><span class="gs-mark">GS</span><div><b>GRAIN SHIELD</b><small>武汉市 · 粮食供应链</small></div></div>
 <div class="sk-header__center"><h1>粮食供应链监测中心</h1><p>{{subtitle}}</p></div>
 <time class="sk-header__time">{{clock}}<small>{{date}}</small></time>
 <nav class="sk-nav" aria-label="展示页导航"><RouterLink v-for="n in navs" :key="n.path" :to="n.path" :class="{'is-active':active===n.path}">{{n.label}}</RouterLink></nav>
 <div class="sk-header__tools">
  <span class="source-state" :class="{demo:!D.online.value}"><i></i>{{D.source.value}}</span>
  <button type="button" :aria-pressed="!autoScroll" @click="autoScroll=!autoScroll">{{autoScroll?'暂停滚动':'继续滚动'}}</button>
  <button type="button" :disabled="D.loading.value" @click="loadScreenData(true)">{{D.loading.value?'刷新中…':'刷新'}}</button>
  <RouterLink class="admin-entry" to="/dashboard">管理后台 ↗</RouterLink>
 </div>
</header>
</template>
<script setup>
import {ref,inject,onMounted,onBeforeUnmount} from 'vue'
import dayjs from 'dayjs'
import {useScreenData,loadScreenData} from '../useScreenData'
defineProps({subtitle:String,active:String})
const D=useScreenData(),autoScroll=inject('screenAutoScroll',ref(true))
const navs=[{path:'/screen/overview',label:'运行总览'},{path:'/screen/alerts',label:'风险预警'},{path:'/screen/dispatch',label:'调度建议'}]
const clock=ref(''),date=ref('');let timer
function tick(){clock.value=dayjs().format('HH:mm:ss');date.value=dayjs().format('YYYY.MM.DD')+'  周'+'日一二三四五六'[dayjs().day()]}
onMounted(()=>{tick();timer=setInterval(tick,1000)})
onBeforeUnmount(()=>clearInterval(timer))
</script>
