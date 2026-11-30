# 粮食仓储 ERP 使用说明

完成老师全部必做及五项加分功能，默认四种粮食：稻谷、小麦、玉米、大米。界面采用轻量ERP工作台和单据/台账结构。
原监测大屏与供应链模块保留在辅助入口；原项目数据保留，新增仓储账套使用wh_前缀表。

## 启动
在仓库根目录执行 docker compose up -d --build
访问 http://127.0.0.1:8088/warehouse
账号：admin/admin123；仓管node/node123；查询dispatcher/dispatch123。

## 业务流程
基础资料维护→库存阈值→入库→出库申请→管理员审批→库存/批次/流水联动。
调拨具有双仓事务，温湿度登记后自动判断预警，统计报表按业务日期导出CSV。
仓管只能维护所属粮库；管理员才能修改档案、阈值及审批。操作日志在系统管理。

## 环境
Docker Desktop Linux容器；后端JDK21/SpringBoot3.3.5/Maven3.9；前端Node20+/Vue3；MySQL8.4。
非Docker运行：backend/mvn spring-boot:run（默认dev使用本地H2）；frontend/npm ci，再npm run dev。
MySQL建表脚本 database/erp_complete_schema.sql 仅用于空库；启动时可由JPA建表。
配套演示数据由WarehouseSeed写入，含四品种、3仓房、340吨库存、对应批次和期初流水。
不要将模拟账套与既有网络库存直接相加，二者分别用于仓储ERP和供应链辅助。

## 验证
backend目录：docker build -f Dockerfile.quality -t grain-erp-quality .
具有JDK21及Maven时：mvn verify；结果target/surefire-reports与target/site/jacoco。
真实黑盒脚本 tests/blackbox.py 默认只连接独立18080端口和grain-erp-acceptance-20261130测试容器，执行写入测试并真实重启测试容器。勿对正式库运行。
浏览器脚本 tests/browser-tests.cjs 使用Playwright+本地Chrome；安装测试依赖后按文件头配置对应路径。测试入口5180，后端18080。
已执行54项通过，详细预期/实际及原始轨迹见交付材料/粮食仓储ERP_20261130。

## 保存的测试实例
交付材料中的“测试实例”目录含可运行jar、前端静态资源、H2现场、compose及说明。
进入该目录执行 docker compose -p grain-erp-saved-test up -d
访问 http://127.0.0.1:18089/warehouse，后端18081。
正常停止 docker compose -p grain-erp-saved-test stop；恢复start。
测试现场保留特意创建的黑盒测试仓、批次、审批与温湿度记录，不混入正式数据库。


## 大量演示数据与滚动
2026-11-30追加DEMO26演示账套：三个粮库各20间演示仓，仍为四种粮食，覆盖空仓/低库存/阈值相等/满仓、不同库龄、出入库/审批/调拨、正常/高温/高湿及解除预警。
通过业务API生成，不直接伪造库存余额或审批流水；原有记录保留。生成脚本为database/generate_erp_demo.py。
运行示例：python database/generate_erp_demo.py --base http://127.0.0.1:8080 --output demo-state
重复运行必须使用同一个output目录，以复用检查点和请求键；未确认操作会停止，不能删除检查点后盲目重发。
该脚本会实际新增演示单据；请先备份，不用于不允许追加演示记录的数据库。
各业务表格使用固定最大高度、表内滚动和固定表头。tests目录npm run scroll可执行真实滚轮/拖动/到底与四品种检查，可通过ERP_BASE和ERP_QA_OUT指定验收地址和结果目录。
当前完整数据与增补报告见交付材料/粮食仓储ERP_20261130/数据扩充_20261130，旧版报告与旧测试归档保留。
