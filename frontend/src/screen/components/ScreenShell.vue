<template><div class="sk-root"><div class="sk-stage">
<ScreenHeader :subtitle="subtitle" :active="active"/>
<section class="sk-kpis" aria-label="核心指标" :style="{gridTemplateColumns:'repeat('+kpiCount+',minmax(0,1fr))'}"><slot name="kpis"/></section>
<main class="sk-main"><slot/></main>
<footer class="sk-footer"><span>Grain Shield · 武汉市粮食供应链风险预警与调度辅助</span><span>{{D.updatedAt.value?'数据更新 '+dayjs(D.updatedAt.value).format('HH:mm:ss'):'正在载入'}}</span></footer>
</div></div></template>
<script setup>
import dayjs from 'dayjs'
import ScreenHeader from './ScreenHeader.vue'
import {useScreenData} from '../useScreenData'
defineProps({subtitle:String,active:String,kpiCount:{type:Number,default:4}})
const D=useScreenData()
</script>
