# 大屏浏览器验收

在仓库根目录安装依赖：
    npm ci --prefix tests
    cd tests
    npx playwright install chromium
    cd ..

启动网站后运行：
    node tests/operations-screen/acceptance.cjs
    node tests/operations-screen/layout-refinement.cjs
    node tests/operations-screen/readability.cjs

默认访问 http://127.0.0.1:8088，使用课程演示管理员登录。测试仅读取业务数据并操作前端筛选。
OPS_BASE 可覆盖地址；CHROME_PATH 可指定本机 Chrome；PLAYWRIGHT_MODULE 可指定 Playwright 模块入口。
结果和截图默认存于 artifacts，不入库。readability 实测 Canvas 刻度间隙及各方案的文本边界。
layout-refinement 的历史脚本比较需要本地修改前备份；干净克隆缺少备份时明确 SKIP，其他检查仍执行。
运输深入测试 tests/transport-browser.cjs、transport-fallback.cjs 依赖开发模式调试对象，应使用隔离测试服务。
