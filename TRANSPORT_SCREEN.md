# 数据中心运输大屏改造

## 修改范围
保留数据中心、风险预警、应急调度、管理后台四个核心入口。
三个业务大屏均采用统一风格和各自业务布局，管理后台保留现有 ERP。

主要文件：
- frontend/src/screen/TransportOverview.vue：三栏大屏、指标、筛选、运输列表及控制。
- frontend/src/screen/components/TransportMap.vue：MapLibre二维地图、图层、道路插值和地图联动。
- frontend/src/screen/pages/NetworkOverview.vue：数据中心接入。
- frontend/src/screen/components/ScreenHeader.vue、frontend/src/router/index.js：四板块导航名称。
- frontend/public/maps/：13区边界、真实合并边界、外围遮罩、道路缓存、底图样式与sources.json。
- backend/src/main/java/com/grainshield/transport/：运输任务、道路、仿真状态与接口。
- backend/src/main/resources/transport/road-cache.json：OSRM道路几何缓存。
- backend/src/test/java/com/grainshield/transport/：道路与运输测试。
- tests/transport-browser.cjs、tests/transport-fallback.cjs：浏览器交互与断网验收。
- frontend/package.json和锁文件：固定MapLibre GL JS 6.20.0，显式打包worker资源。

## 启动与访问
仓库根目录执行：docker compose up -d --build
登录后打开：http://127.0.0.1:8088/screen/overview
默认道路监控，可切换全局流向；后者弧线表示运输关系，不作为行车道路。
管理员或调度员可操作开始、暂停、恢复、完成和重置；仓管账号只读。
原ERP：http://127.0.0.1:8088/warehouse

接口：
- GET /api/transport/snapshot：同一快照返回统计、任务、车辆位置、区域指标、路线和节点。
- POST /api/transport/simulation：受角色校验的仿真操作。

## 数据与来源
采用公开DataV武汉13区边界，实际核对区名、数量和多边形几何，合并生成市界及外围遮罩。
依据DataV官方坐标格式说明，将GCJ-02边界近似转换至WGS84以叠加OSM底图；不是测绘级数据。
OpenFreeMap提供在线OSM矢量底图；使用中文地图来源标注，保留 OpenFreeMap、OpenMapTiles 和 OpenStreetMap 的署名链接。
OSRM driving缓存7条真实道路路线，跳过初始化时封闭线路。路线来自普通道路规划，不代表货车专用通行许可或实时路况。
数据URL、下载时间、边界SHA-256及许可链接见frontend/public/maps/sources.json。

24辆SIM编号车辆和运输任务来自后端仿真，每2秒更新，前端沿道路几何平滑插值。完成后保存仿真历史并开始新一轮装车，保持演示持续运行。
历史模拟记录与当前任务均标注SIMULATED；既有设施节点根据来源标记SIMULATED或UNVERIFIED，不将未核验坐标宣称为真实设施定位。
未接入任何实时GPS；AuthorizedPositionProvider仅是未来授权接入扩展点。运输仿真不扣改原仓储库存。

## 测试与保存
后端33项测试通过，含原仓储回归以及道路插值、暂停恢复、权限、筛选、历史保留。
浏览器主要14项通过，另有全屏和断网回退2项；覆盖1920×1080、1440×900和1366×768。
检查实际地图渲染、沿路移动、列表定位、节点库存、图层开关、筛选、自动滚动及其他三板块。
先前验收中的等待/匹配问题与地图worker问题保留在本地首次记录，修正后复测。

结果与截图：artifacts/transport-screen/（本地保留并从Git排除）。
独立运输测试后端：grain-transport-acceptance-v3-20261130，端口18084，文件库位于artifacts/transport-screen/test-data/。
开发验收：前端npm run dev -- --config vite.transport.config.js --host 127.0.0.1 --port 5181。
浏览器脚本依赖Vue开发模式的组件观察接口；正式部署另做真实渲染与入口检查。

## 实际限制
在线瓦片和字体需要网络；资源失败时明确提示，并继续显示本地边界、缓存道路和车辆。离线不宣称具备完整在线底图。
设施坐标未逐一独立核验，没有授权GPS、实时交通和货车限行接口。
现有前端工具链npm audit仍报告4项告警（2 moderate、2 high），本次未使用破坏性跨版本自动升级；日志保留。
