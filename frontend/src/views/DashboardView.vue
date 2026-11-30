<template><div class="page-shell admin-home">
<div class="page-title-row"><div><h1 class="page-title">工作台</h1><p class="admin-subtitle">库存、风险与调度，集中处理。</p></div><el-button :loading="loading" @click="load">刷新</el-button></div>
<el-alert v-if="error" :title="error" type="error" show-icon :closable="false"/>
<div class="admin-metrics"><div v-for="m in metrics" :key="m[0]"><span>{{m[0]}}</span><strong>{{data?data.kpis?.[m[1]]??'—':'—'}}<small>{{m[2]}}</small></strong></div></div>
<div class="admin-shortcuts"><RouterLink to="/basic-data"><el-icon><Coin/></el-icon><span>维护基础数据</span><span>→</span></RouterLink><RouterLink to="/alerts"><el-icon><Bell/></el-icon><span>处理风险告警</span><span>→</span></RouterLink><RouterLink v-if="auth.isDispatcher" to="/dispatch"><el-icon><Guide/></el-icon><span>生成调度建议</span><span>→</span></RouterLink></div>
<section class="glass-card"><div class="card-head"><h2 class="card-title">待处理告警</h2><RouterLink to="/alerts" class="admin-link">查看全部 →</RouterLink></div><el-table :data="openAlerts" v-loading="loading" max-height="430" empty-text="暂无待处理告警"><el-table-column label="影响对象" min-width="150"><template #default="s">{{s.row.nodeName||s.row.routeName||"区域告警"}}</template></el-table-column><el-table-column label="风险类型" min-width="115"><template #default="s">{{LABEL.riskType[s.row.riskType]||s.row.riskType}}</template></el-table-column><el-table-column label="风险等级" width="100"><template #default="s"><StatusTag :value="s.row.level"/></template></el-table-column><el-table-column label="触发时间" min-width="170"><template #default="s">{{s.row.alarmTime?.replace('T',' ').slice(0,19)}}</template></el-table-column><el-table-column label="操作" width="90"><template #default><el-button link type="primary" @click="$router.push('/alerts')">查看</el-button></template></el-table-column></el-table></section>
</div></template>
<script setup>
import {ref,computed,onMounted} from 'vue'
import api from '../api/client'
import {useAuthStore} from '../stores/auth'
import StatusTag from '../components/StatusTag.vue'
import {LABEL} from '../screen/useScreenData'
const auth=useAuthStore(),data=ref(null),loading=ref(false),error=ref('')
const metrics=[['供应链节点','nodes','个'],['待处理告警','openAlerts','条'],['调度建议','plans','条'],['可用车辆','availableVehicles','辆']]
const openAlerts=computed(()=>(data.value?.latestAlerts||[]).filter(a=>!['CLOSED','IGNORED'].includes(a.status)))
async function load(){loading.value=true;error.value='';try{data.value=await api.get('/dashboard')}catch(e){error.value=e.message}finally{loading.value=false}}
onMounted(load)
</script>
