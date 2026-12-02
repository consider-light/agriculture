import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/login', component: () => import('../views/LoginView.vue'), meta: { public: true } },
  {
    path: '/', component: () => import('../layout/MainLayout.vue'), redirect: '/warehouse',
    children: [
      { path: 'prices', component: () => import('../views/PriceMonitorView.vue'), meta: { title: '粮价监测' } },
{ path: 'warehouse', component: () => import('../views/WarehouseView.vue'), props: { section: 'home' }, meta: { title: '工作台' } },
{ path: 'warehouse/documents', component: () => import('../views/WarehouseView.vue'), props: { section: 'documents' }, meta: { title: '业务单据' } },
{ path: 'warehouse/inventory', component: () => import('../views/WarehouseView.vue'), props: { section: 'inventory' }, meta: { title: '库存台账' } },
{ path: 'warehouse/batches', component: () => import('../views/WarehouseView.vue'), props: { section: 'batches' }, meta: { title: '批次与库龄' } },
{ path: 'warehouse/environment', component: () => import('../views/WarehouseView.vue'), props: { section: 'environment' }, meta: { title: '温湿度监测' } },
{ path: 'warehouse/reports', component: () => import('../views/WarehouseView.vue'), props: { section: 'reports' }, meta: { title: '统计报表' } },
{ path: 'warehouse/settings', component: () => import('../views/WarehouseView.vue'), props: { section: 'settings' }, meta: { title: '基础资料', roles: ['ADMIN'] } },
      { path: 'dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '工作台' } },
      { path: 'basic-data', component: () => import('../views/BasicDataView.vue'), meta: { title: '基础数据' } },
      { path: 'rules', component: () => import('../views/RulesView.vue'), meta: { title: '风险规则', roles: ['ADMIN'] } },
      { path: 'state-data', component: () => import('../views/StateDataView.vue'), meta: { title: '状态数据', roles: ['ADMIN','NODE_MANAGER'] } },
      { path: 'alerts', component: () => import('../views/AlertsView.vue'), meta: { title: '风险告警' } },
      { path: 'dispatch', component: () => import('../views/DispatchView.vue'), meta: { title: '调度建议', roles: ['ADMIN','DISPATCHER'] } },
      { path: 'users', component: () => import('../views/UsersView.vue'), meta: { title: '用户权限', roles: ['ADMIN'] } },
      { path: 'configs', component: () => import('../views/ConfigsView.vue'), meta: { title: '系统配置', roles: ['ADMIN'] } },
      { path: 'logs', component: () => import('../views/LogsView.vue'), meta: { title: '操作日志', roles: ['ADMIN'] } }
    ]
  },
  /* ------- 深色大屏（全屏，无侧边栏） -------
     大屏作为系统主界面，可直接访问（便于演示/大屏投放）；
     如需强制登录，去掉各路由的 meta.public 即可。 */
  { path: '/screen/overview', component: () => import('../screen/pages/NetworkOverview.vue'), meta: { title: '数据中心', public: true } },
  { path: '/screen/basic', redirect: '/basic-data' },
  { path: '/screen/alerts', component: () => import('../screen/pages/AlertScreen.vue'), meta: { title: '风险预警大屏', public: true } },
  { path: '/screen/dispatch', component: () => import('../screen/pages/DispatchScreen.vue'), meta: { title: '应急调度大屏', public: true } },

  { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue') }
]

const router = createRouter({ history: createWebHistory(), routes })
router.beforeEach((to) => {
  const auth = useAuthStore()
  if (!to.meta.public && !auth.isLoggedIn) return '/login'
  if (to.path === '/login' && auth.isLoggedIn) return '/warehouse'
  if (to.meta.roles && !to.meta.roles.includes(auth.user?.role)) return '/dashboard'
})
export default router
