# 全国粮价监测

入口：管理后台侧栏「粮价监测」，`http://localhost:8088/prices`。沿用原系统登录，管理员可以手动更新行情，其他登录角色可以查看。

## 数据口径

|业务粮种|价格品种|来源|频率与展示|
|---|---|---|---|
|稻谷|早籼稻，品种编号 1444|农业农村部全国农产品批发市场价格信息系统|批发市场日价；明确为稻谷子类|
|小麦|小麦（国标三等）|国家统计局流通领域重要生产资料市场价格公告|旬价；保留统计起止日期和发布日期|
|玉米|玉米，品种编号 9|农业农村部|批发目录玉米，不混入鲜食玉米编号155|
|大米|大米，品种编号 6|农业农村部|批发市场日价|

同时尝试农业农村部小麦编号1，存在真实报价时可通过「批发市场日价」查看；没有报价时，优先行情使用国家统计局原粮旬价，不以面粉替代小麦。国家统计局玉米、大米旬价也可分别切换查看。日价和旬价始终为独立序列。

所有展示价格统一为元/公斤；国家统计局原始元/吨除以1000，数据库保留原价和原单位。市场均价为所选日期已采集市场报价的算术平均，不是按交易量加权的全国指数。市场样本数量会随日期变化，悬停趋势点可查看当日市场数。

## 中国地图与走势图

复用项目已有中国 GeoJSON，由 ECharts 原生地图渲染。地图展示所选粮种最新报价日期的地区样本均价及覆盖，不表示种植面积或产量。地区通过官方市场目录精确匹配；匹配不到的市场保留在表格中，地区标为「待匹配」，不猜测省份。灰色省份表示暂无报价，不表示价格为零。点击有报价的地区可筛选，再次点击可取消；也可使用地区下拉菜单。

国家统计局全国旬价没有分省报价，切换后显示全国指标及统计期，不给地图填入虚构数值。日价从实际采集日起积累，不插值生成过去的数据；只有一个日期时显示一个实际数据点。

## 官方来源适配

- 农业农村部主页：https://pfsc.agri.cn/
- 品种树：`GET /price_portal/sys-user-relation/getVarietiesTree`
- 市场地区树：`GET /price_portal/sys-user-relation/getTreeByProvinceName`
- 公开图表：`POST /price_portal/index/getMarketReportPriceChart?varietyID=<编号>`，编号在查询字符串中。
- 国家统计局发布目录：https://www.stats.gov.cn/sj/zxfb/
- 已验证旬价公告示例：https://www.stats.gov.cn/sj/zxfb/202611/t20261123_1965935.html

农业农村部公开图表响应按其公开前端编码格式解码，动态读取同站公开应用脚本中的格式参数，无硬编码授权凭证，不接触需验证码的报价表格接口。遇到拒绝、验证码、编码变化或解析失败记录采集问题并保留已存数据，不绕过访问限制。此接口来自公开网站前端，不是承诺稳定性的正式开放API；不能保证每个粮种每天都有报价。没有证据保证每天上午固定时刻更新。

国家统计局从官方目录发现最新旬报。首次初始化同时导入6份已逐一实测取得的官方历史公告，地址见 `PriceSources.NBS_BOOTSTRAP`；每次重采最新两份已知公告以接收修正，其余已有公告不重复下载。公告中桌面与移动端的重复表格按品种、统计期去重。

## 历史快照与持久化

`backend/src/main/resources/prices/observed-snapshots.json` 保存本次集成前接口实测取得的2026-12-01早籼稻、玉米、大米原始图表值及市场目录，共39条报价。启动时仅导入不存在的自然键，保留原始报价日期、响应时间，不覆盖后续修正。记录 `acquisition=OBSERVED_SNAPSHOT`；在线采集记录为 `LIVE_API`。这批数据为真实接口快照，不是模拟业务数据。

新建两张独立表：`grain_price_quote`、`grain_price_sync`，不改动库存账、业务单据或原有演示数据。自然键为来源、品种编号、市场、报价日期的 SHA-256；同一记录重复采集不新增行，价格修正更新修订计数。保留原始单位、源地址、响应哈希、首次和最近采集时间。旬价保存统计起止日期及发布日期。采集日志记录成功、部分成功、失败及中断和数量。数据库沿用当前 MySQL 持久卷。

## 采集与恢复

- 启动后异步采集一次，每日北京时间11:30和16:30定时采集；服务必须运行。
- 管理员点击「更新行情」立即提交后台采集；同一进程只运行一个任务，手动触发间隔至少60秒。
- 单个官方请求连接超时10秒、请求超时20秒；只允许两个固定官方HTTPS站点，不跟随重定向。
- 部分来源无报价时继续保存其余真实数据，页面保留各品种真实日期。
- 重启时将遗留RUNNING日志标为INTERRUPTED，随后重新采集。失败不会清空历史。
- 价格页面每15秒刷新本地数据库展示，并非每15秒请求官方站点。

## 接口与运行

```text
GET /api/prices/dashboard?grain=RICE&provider=AUTO&days=180&province=&keyword=
POST /api/prices/sync
```

粮种：PADDY/WHEAT/CORN/RICE；来源：AUTO/PFSC/NBS；天数1—730。所有查询需要登录，采集需要ADMIN。接口不允许用户输入外部URL。可用 `app.prices.enabled=false` 禁用启动及定时采集（测试环境已禁用），无需改API认证配置。

```powershell
cd D:\information-system\grain-shield-system
docker compose up -d --build backend frontend
docker build -f backend/Dockerfile.quality -t grain-price-quality backend
$env:PLAYWRIGHT_MODULE='C:\Users\stc_0\information-system-ui-20261130\frontend\node_modules\playwright'
$env:ERP_QA_OUT='C:\Users\stc_0\grain-price-qa'
node tests/price-monitor/browser_qa.cjs
```

## 备份与证据

原导航和布局备份在 `artifacts/price-monitor/before`，验收证据在 `artifacts/price-monitor/evidence`，报告见 `docs/PRICE_MONITOR_ACCEPTANCE.md`。备份只用于回退导航修改；不要删除数据库卷。截图、实际接口响应、测试结果均保留本地，价格解析测试采用已保存的真实快照，不依赖测试时外网。
