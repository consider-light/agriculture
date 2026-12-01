# 测试复现

需要 Docker Desktop、Python 3.9+；浏览器检查还需要 Node20+。

## 1. 启动隔离环境

在仓库根目录：

    docker compose -p agriculture-test -f docker-compose.test.yml up -d --build

测试界面 http://127.0.0.1:18090/warehouse；测试后端 http://127.0.0.1:18082。
独立容器 agriculture-test-backend 使用 .test-data/ 文件数据库；不会连接常规 MySQL。

后端构建会执行24项白盒/事务集成测试。报告位于镜像的 /app/quality/surefire 和 /app/quality/jacoco，可以用 docker cp 导出；本地 Maven verify 的结果位于 backend/target/。

## 2. HTTP 黑盒

PowerShell：

    $env:GRAIN_TEST_URL='http://127.0.0.1:18082'
    $env:GRAIN_TEST_CONTAINER='agriculture-test-backend'
    python tests/blackbox.py

Bash：

    GRAIN_TEST_URL=http://127.0.0.1:18082 GRAIN_TEST_CONTAINER=agriculture-test-backend python tests/blackbox.py

脚本通过实际JWT登录、创建独立测试仓与单据、检查角色拒绝、边界和三账一致性，并真实重启上述测试容器。
结果保存在 tests/results/blackbox/，包括用例CSV/JSON、HTTP轨迹、CSV导出和重启前后快照。
GRAIN_TEST_OUTPUT 可指定结果根目录。脚本禁止连接8080业务端口。

## 3. 浏览器业务检查

    cd tests
    npm ci
    npx playwright install chromium

PowerShell：

    $env:GRAIN_UI_URL='http://127.0.0.1:18090'
    npm run browser

Bash：

    GRAIN_UI_URL=http://127.0.0.1:18090 npm run browser

默认使用 Playwright 安装的 Chromium；如使用现有Chrome，可设置 CHROME_PATH 为真实可执行文件路径。
PLAYWRIGHT_MODULE 可指向已有Playwright模块。浏览器脚本检查15项页面/入库/审批/读数/下载/权限/手机布局行为，会在隔离实例中新增业务记录。
截图与用例保存在 tests/results/browser/。浏览器输入失败时以实际测试结果为准。

## 4. 大量数据与滚动

先在仓库根目录生成大量模拟数据：

    python database/generate_erp_demo.py --base http://127.0.0.1:18082 --output demo-state-test

然后在 tests/：

    npm run scroll

默认 ERP_BASE 为 http://127.0.0.1:18090，结果写入 tests/results/scroll/。
可设置 ERP_BASE、ERP_QA_OUT 指定其他允许测试的实例与输出目录。
13项检查包括工作台两张表、出库/入库/调拨/流水、库存/批次/温湿度/报表/仓房、后台日志，以及四品种选择；对各大表真实执行滚轮、拖动滚动条与到底。

## 5. 数据保留与停止

    docker compose -p agriculture-test -f docker-compose.test.yml stop
    docker compose -p agriculture-test -f docker-compose.test.yml start

检查点、数据库、会话、原始测试日志和构建产物均在 .gitignore 中排除。
重复生成演示数据使用相同输出目录，保留检查点；遇到未确认的业务写入，脚本会停止，检查现场后再处理。

## 6. 最新业务大屏

数据中心、风险预警、应急调度的只读可视化验收见 [operations-screen/README.md](operations-screen/README.md)。保留上述隔离实例和已有写入测试。
