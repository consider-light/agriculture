# 粮价监测部署与验收报告

验收日期：2026-12-02T09:28:46；服务：http://localhost:8088/prices

## 已完成

管理后台新增粮价监测入口、四粮种指标卡、独立日价/旬价曲线、中国报价分布地图、地区筛选、市场对比和可滚动报价表。小麦全国旬价页面自动收起无分省数据的空面板。地图真实点击已通过浏览器联动测试。

启动、定时与管理员手动采集均已实现。已保存真实报价、历史旬价、首次实测日价快照及采集日志。原有四个核心板块、登录认证和库存业务保持正常。

## 本次实测数据

下表为验收时本地已采集样本；官方行情更新时市场数量与均价会变化。价格为元/公斤。

|粮种|实际品种|来源|报价/统计期末|价格|样本数|
|---|---|---|---|---|---|
|稻谷|早籼稻|PFSC|2026-12-01|2.2|1|
|小麦|小麦（国标三等）|NBS|2026-11-20|2.4508|1|
|玉米|玉米|PFSC|2026-12-02|3.8088|8|
|大米|大米|PFSC|2026-12-02|4.9846|13|

早籼稻今天的官方日价为空，显示已采集的上一实际报价日期。小麦使用国标三等原粮旬价，不以面粉代替。稻谷早籼稻只有单市场样本，不代表全国加权均价。国家统计局玉米和稻米旬价另有独立来源选项。

## 后端测试

通过 45 项，失败0、错误0、跳过0。使用Docker Java21/Maven和隔离H2数据库，测试环境禁止外部采集。

|测试集|通过数量|
|---|---|
|com.grainshield.GrainShieldApplicationTests|1|
|com.grainshield.prices.PriceFlowTests|7|
|com.grainshield.prices.PriceSourceTests|5|
|com.grainshield.transport.RoadMathTests|4|
|com.grainshield.transport.TransportFlowTests|5|
|com.grainshield.warehouse.StockMathTests|6|
|com.grainshield.warehouse.WarehouseFlowTests|17|

新增价格测试12项涵盖真实官方样本解析、公开响应解码、元/吨换算、重复表格去重、异常输入和未来日期、未知地区、重复采集、报价修订、来源隔离、故障保留历史、权限与参数、中断恢复、冷却去重和历史快照不覆盖后续修正。单个测试包含多个断言。原有33项业务测试同时通过。

JaCoCo沿用项目原配置，仅覆盖原仓储包；本报告不将其误报为新增价格代码的覆盖率。

## 浏览器测试

通过 30 项检查，无页面JavaScript异常。桌面1600、1366及手机390像素宽度均无页面横向溢出；报价表内部按需滚动。

|检查项|结果|
|---|---|
|Four grain cards|PASS|
|Sidebar price entry|PASS|
|Desktop no horizontal overflow|PASS|
|Trend, map and comparison charts rendered|PASS|
|稻谷 has real latest quote|PASS|
|稻谷 positive price|PASS|
|小麦 has real latest quote|PASS|
|小麦 positive price|PASS|
|Wheat raw grain ten-day|PASS|
|Wheat historical periods|PASS|
|National period has no fabricated provinces|PASS|
|玉米 has real latest quote|PASS|
|玉米 positive price|PASS|
|大米 has real latest quote|PASS|
|大米 positive price|PASS|
|Province filter keeps only selected markets|PASS|
|Map has visible area|PASS|
|Province selection changes visible market rows|PASS|
|Map contains real price-colored province|PASS|
|Actual map click filters province|PASS|
|Quote table scrolls when needed and fits current sample|PASS|
|No overflow 1366|PASS|
|No overflow 390|PASS|
|Existing page renders /warehouse|PASS|
|Existing page renders /screen/overview|PASS|
|Existing page renders /screen/alerts|PASS|
|Existing page renders /screen/dispatch|PASS|
|No JavaScript errors|PASS|
|Production node cannot trigger collection|PASS|
|Production price data requires login|PASS|

## 重启与原数据保护

- 真实重启后端：重启前71条报价，重启后77条；此前全部自然键保留，新增条目来自重启后的实际官方采集。
- MySQL库存余额逐行比对：244行，重启前后完全一致。
- 管理后台库存业务概览在部署前后JSON比较一致。
- 事务故障保留已有数据、遗留RUNNING日志恢复、重复采集幂等另经隔离自动测试验证。

## 运行命令

```powershell
cd D:\information-system\grain-shield-system
docker compose up -d --build backend frontend
docker compose ps
```

访问管理后台侧栏「粮价监测」。管理员可更新行情；系统每天北京时间11:30、16:30自动采集，并在启动时采集一次。页面每15秒从本地服务读取展示。

## 数据限制与待持续观察

- 官网图表接口不是有稳定性承诺的开放API；单粮种当日无报价时保留上次实际日期。当前采集状态PARTIAL表示部分粮种日价为空，其余来源正常写入。
- 稻谷采用明确标注的早籼稻子类；小麦为旬价，不能展示虚构的每日变化。
- 中国地图表达报价覆盖与样本价格，不表达未经验证的作物种植/产量分布。
- 历史日价仅有已实际采集日期；没有生成过去一年的假曲线。旬价有6期已核实官方公告。
- 定时器已配置并随应用运行，不能把尚未到达的下一次定时采集记为已经执行。

## 文件与证据

- 数据来源与接口说明：`docs/PRICE_MONITOR.md`
- 后端实现：`backend/src/main/java/com/grainshield/prices/`
- 可复现历史快照：`backend/src/main/resources/prices/observed-snapshots.json`
- 新增后端测试：`backend/src/test/java/com/grainshield/prices/`
- 管理页面：`frontend/src/views/PriceMonitorView.vue`
- 浏览器验收脚本：`tests/price-monitor/browser_qa.cjs`
- 报价JSON、库存比较、重启比较、截图及Maven测试原件：`artifacts/price-monitor/evidence/`
- 原始导航备份：`artifacts/price-monitor/before/`

本次完成本地部署，未执行远程Git推送。
