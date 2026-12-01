# 风险预警与应急调度大屏改版验收

## 访问地址
- 风险预警：http://127.0.0.1:8088/screen/alerts
- 应急调度：http://127.0.0.1:8088/screen/dispatch
- 数据中心：http://127.0.0.1:8088/screen/overview
- 管理后台：http://127.0.0.1:8088/warehouse

## 页面变化
统一沿用数据中心的深蓝背景、青色边框、顶部四入口、时间区、三栏布局和图表样式。
风险预警展示待处置风险等级、风险类型、近七日发生趋势、风险节点分布、重点节点与告警详情。
应急调度展示供应链库存缺口、方案状态、可用库存与非仿真车辆、方案路线、起运与接收节点和方案依据。
告警处理、方案确认和执行保留在已有业务管理页面。列表点击联动详情及地图；支持筛选、滚动、暂停轮播和 30 秒刷新。

## 数据口径
页面直接读取 /api/alerts、/api/dispatch、/api/nodes、/api/routes、/api/inventories、/api/vehicles。
待处置为非 CLOSED、非 IGNORED 告警；道路告警的受影响节点包括线路两端。
风险类型统计当前筛选范围的全部告警，风险等级统计其中待处置告警，趋势按告警发生日期统计。
待确认方案为 DRAFT、ADJUSTED；待确认调拨量为这些方案建议数量之和。
库存缺口逐条按 max(安全库存－可用库存,0) 计算，再汇总，使用供应链台账，不混用仓储 ERP 台账。
可调度车辆排除 SIM- 前缀的运输仿真车辆。方案建议量不当作已执行出库量。
调度线路按后端 routePath 中的路线名称匹配道路缓存，支持多段路线；缺少几何的部分显示文字路径及覆盖说明。
未接入模拟车辆轨迹来冒充真实调拨任务；未增加告警、方案、训练或统计记录。

## 排版与验证
已检查 1920×1080、1440×900、1366×768、390×844。
桌面三栏完整显示；移动端改为纵向排列。长详情在面板内滚动，操作入口固定在底部。
地图图例根据版权文字实际高度自动避让。缺口图将节点与品种分行，完整名称可从图表提示查看。
已查看实际导出截图；针对小屏图例与版权重叠、操作入口被长详情挤出的问题进行了修复和复测。

验收时间：2026-11-30T13:17:04.236Z
验收地址：http://127.0.0.1:8088
浏览器自动检查：70 项全部通过；JavaScript 异常 0。
实际记录：{"alerts": 30, "plans": 3, "nodes": 12, "routes": 8, "inventories": 24, "vehicles": 28}。

## 保存的测试实例
- tests/operations-screen/acceptance.cjs：可重复执行的浏览器验收脚本。
- artifacts/operations-screen/acceptance.json：最终逐项结果。
- artifacts/operations-screen/business-records.json：本次读取的业务数据快照，不含登录令牌。
- artifacts/operations-screen/alerts-*.png、dispatch-*.png：正式地址的四种尺寸截图。
- artifacts/operations-screen/before/：修改前文件备份。
- artifacts/operations-screen/resolved-mobile-attribution.txt：已修复的移动端图例回归问题记录。

运行验收：
    node tests/operations-screen/acceptance.cjs
默认使用本机已安装的 Playwright 和 Chrome。其他机器先提供 Playwright，可通过 PLAYWRIGHT_MODULE 指向其模块入口。
OPS_BASE 可以覆盖测试站点地址，OPS_OUT 可以覆盖结果目录。测试账号使用现有课程演示管理员。
验收只读取业务数据，不执行告警处置、方案确认、库存调拨等操作。

## 部署与限制
前端构建及 Docker 前端镜像构建通过，已重新部署 grain-shield-frontend。
    docker compose up -d --build --no-deps frontend
本次修改涉及 OperationScreen.vue、operationsData.js、operations-screen.css，以及 TransportMap.vue 的可选业务模式。
已有数据中心仍使用运输模式，浏览器回归检查通过。四个核心入口全部保留。
OSM 在线底图依赖外部资源；连接异常时显示提示，仍展示本地边界和已有道路。
当前 3 条调度方案按实际数据展示，记录超过面板高度时自动出现滚动，不为填充版面增加虚构方案。
地图定位使用系统节点坐标，不获取用户个人位置。数据库结构和既有业务流程保持不变。
