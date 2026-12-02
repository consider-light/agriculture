# Agriculture · 粮食调度中心与仓储 ERP

面向课程实验的粮食仓储管理系统。采用简洁的 ERP 工作台、业务单据、库存台账和审批界面，保留供应链监测大屏与调度辅助模块。

![ERP 工作台](docs/screens/erp-workbench.png)


## 2026-12-01 最新界面

四个核心板块：数据中心、风险预警、应急调度、管理后台。采用统一深蓝风格，分别展示运输、告警、资源缺口和调拨方案。

- 数据中心：http://localhost:8088/screen/overview
- 风险预警：http://localhost:8088/screen/alerts
- 应急调度：http://localhost:8088/screen/dispatch
- 管理后台：http://localhost:8088/warehouse

![数据中心](docs/screens/data-center-current.png)
![风险预警](docs/screens/risk-alerts-current.png)
![应急调度](docs/screens/dispatch-current.png)

地图采用武汉行政边界与道路缓存。SIM 车辆及运输任务由后端仿真生成，不代表实时 GPS，也不扣改仓储库存。在线底图需网络，来源保留中文署名与链接。

已优化地图对齐、运量刻度间距及协同链路文字显示。启动命令仍为 docker compose up -d --build。
详见[运输大屏说明](TRANSPORT_SCREEN.md)、[业务大屏说明](docs/OPERATIONS_SCREENS.md)和[浏览器测试](tests/operations-screen/README.md)。

## 快速启动

需要 Docker Desktop（Linux 容器）。

    git clone https://github.com/dhdjasdhaj/agriculture.git
    cd agriculture
    docker compose up -d --build

- ERP：http://localhost:8088/warehouse
- 监测大屏：http://localhost:8088/screen/overview
- 后端健康检查：http://localhost:8080/actuator/health
- 接口文档：http://localhost:8088/swagger-ui/index.html

| 演示账号 | 密码 | 仓储权限 |
| --- | --- | --- |
| admin | admin123 | 档案、阈值、单据、审批、调拨、查询 |
| node | node123 | 江夏粮库仓管，办理所属粮库业务 |
| dispatcher | dispatch123 | 仓储查询，保留供应链调度功能 |

这些是课程演示账号及本地演示配置。部署到其他环境时使用自己的配置，勿将个人密钥提交仓库。

正常停止和恢复：

    docker compose stop
    docker compose start

## 功能

- 四种初始粮食：**稻谷、小麦、玉米、大米**；仓房、品种档案可维护。
- 入库同时记录业务日期、生产批次、登录操作者，并更新库存和批次余额。
- 出库申请进入待审批；管理员通过后按先进先出扣减，驳回不扣库存。
- 最低库存按仓房与品种设置；库存小于阈值报警，补至阈值自动解除。
- 多粮库调拨使用双仓锁和同一事务，保留原批次和生产日期。
- 批次台账显示粮龄、库龄、剩余数量及生产日期。
- 人工登记温湿度，支持温度、湿度、双项超限与恢复正常。
- 按仓房、品种、日期查询库存、流水和统计报表，导出 UTF-8 BOM CSV。
- 角色与所属粮库权限在后端校验，操作日志位于系统管理。
- 业务表格支持固定表头、鼠标滚轮、拖动滚动条和滚动到底。

核心一致性：**库存余额 = 库存流水净额 = 批次余额合计**。非法数量、超容、库存不足或批次冲突会拒绝并回滚；重复请求与重复审批不会重复记账。

## 生成大量演示数据

全新启动先建立四种粮食、3间仓房、340吨配套期初库存、批次和流水。扩充需要 Python 3.9+，仅使用标准库。

    python database/generate_erp_demo.py --base http://127.0.0.1:8080 --output demo-state

该命令真实追加带 DEMO26 标记的模拟业务记录：三个粮库各20间演示仓，覆盖空仓、低库存、阈值相等、满仓、不同库龄、审批三种状态、跨库调拨与温湿度预警。

在本次正式演示库中，扩充后实际验证了：

| 项目 | 数量 |
| --- | ---: |
| 仓房 | 63 |
| 粮食品种 | 4 |
| 库存组合 | 252 |
| 批次 | 1,096 |
| 库存流水 | 1,771 |
| 出库单 | 1,047 |
| 调拨单 | 120 |

数量来自本地实测快照；新环境的基础数据或运行顺序不同，数量可能不同。数据不会随 Git 克隆自动写入。

脚本通过业务 API 建账，不清空原记录。重复运行应使用**同一个 output 目录**以保留检查点；上次未确认的操作会停止，需检查日志，避免盲目重复写入。数据来自模拟生成，不是粮库真实经营台账。

## 隔离测试

仓库提供独立测试配置，与常规 8088/8080 和本地旧测试实例分开：

    docker compose -p agriculture-test -f docker-compose.test.yml up -d --build

- 测试界面：http://localhost:18090/warehouse
- 测试后端：http://localhost:18082
- 测试数据：本地 .test-data/，不进入 Git

白盒与集成测试使用独立内存 H2；构建测试后端时执行 Maven verify，并生成 JUnit、JaCoCo。

    cd backend
    mvn verify

也可直接使用包含 Maven 和 JDK21 的 Docker 构建：

    docker build -f backend/Dockerfile.quality -t agriculture-quality backend

黑盒、浏览器和滚动检查的执行顺序与配置见 [tests/README.md](tests/README.md)。黑盒会新增测试单据并真实重启指定测试容器，浏览器业务测试也会写入测试数据，统一连接隔离测试实例。

本地已执行的结果与范围见 [VALIDATION.md](VALIDATION.md)。运行日志、数据库快照、账号会话和个人交付文件均保留在本地，不随源码上传。

## 技术与目录

Vue 3、Vite、Element Plus、ECharts、Spring Boot 3.3.5、Java21、Maven3.9、MySQL8.4；测试使用 H2，测试脚本使用 Python 和 Playwright。

    backend/                 Spring Boot 与仓储事务、权限、白盒测试
    frontend/                ERP 界面、监测大屏与供应链辅助
    database/                空库建表脚本、四品种与演示生成脚本
    tests/                   HTTP 黑盒、真实浏览器及滚动测试
    docs/                    界面截图和补充说明
    docker-compose.yml       常规 MySQL 演示部署
    docker-compose.test.yml   独立 H2 验收环境

本地开发需要 Java21、Maven3.9、Node20+。后端在 backend/ 执行 mvn spring-boot:run（默认 dev 使用 H2）；前端在 frontend/ 执行 npm ci 和 npm run dev，默认代理后端8080。

## 数据与文档说明

- [仓储使用说明](README_ERP.md)
- [测试与验证记录](VALIDATION.md)
- [界面简化说明](UI_SIMPLIFICATION.md)
- [历史供应链模块映射](SYSTEM_MAPPING.md)

database/erp_complete_schema.sql 用于空 MySQL 库，也可由 JPA 初始化。WarehouseSeed 提供配套演示期初数据。
database/real_data_import.sql、generated_sim_data.sql、gen_more_data.py 是历史辅助资料，默认启动不会执行；其中历史来源描述未在本次独立核查，请勿把它们当作已验证的真实经营数据。新增 ERP 演示统一使用 generate_erp_demo.py。
仓房库存 wh_balance 与供应链辅助的 inventory 账套独立，不应将二者直接相加。

## 全国粮价监测

管理后台新增「粮价监测」，访问 `/prices`。支持稻谷（早籼稻子类）、小麦原粮、玉米、大米的官方行情、独立日价/旬价走势、中国报价分布地图与历史保存。详见[数据口径与运行说明](docs/PRICE_MONITOR.md)和[部署验收报告](docs/PRICE_MONITOR_ACCEPTANCE.md)。
