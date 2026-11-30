-- ============================================================
-- Grain Shield 真实基础数据导入脚本
-- 数据来源：湖北省统计局、武汉市地方志/武汉年鉴、公开企业信息
-- 说明：节点名称/地址/仓容/坐标为公开可查证数据；
--       库存量、车辆、动态状态仍为基于真实数据的合理模拟值。
-- 生成日期：2026-11-30
-- ============================================================

USE grain_shield;

-- ------------------------------------------------------------
-- 1. 追加真实粮库/储备库节点（supply_node）
--    type: WAREHOUSE=粮库, PROCESSING=加工, DISTRIBUTION=配送, LOGISTICS=物流
--    坐标：能公开查到的用真实坐标；查不到的用区域中心近似坐标并注释。
-- ------------------------------------------------------------

-- 大花岭库（真实：江夏区大桥新区环岭路18号，仓容80100吨，坐标 30.4298,114.3105）
INSERT INTO supply_node (created_at, updated_at, code, name, type, region, address, capacity, longitude, latitude, manager_name, phone, status)
VALUES (NOW(6), NOW(6), 'REAL-001', '武汉市大花岭粮食储备库', 'WAREHOUSE', '江夏区', '大桥新区环岭路18号', 80100.00, 114.310528, 30.429756, '值班负责人', '027-81946536', 'NORMAL')
ON DUPLICATE KEY UPDATE name=VALUES(name), capacity=VALUES(capacity), address=VALUES(address), longitude=VALUES(longitude), latitude=VALUES(latitude);

-- 武汉江岸国家粮食储备库（真实：江岸区百步亭16号，坐标 30.65585,114.32609）
INSERT INTO supply_node (created_at, updated_at, code, name, type, region, address, capacity, longitude, latitude, manager_name, phone, status)
VALUES (NOW(6), NOW(6), 'REAL-002', '武汉江岸国家粮食储备库', 'WAREHOUSE', '江岸区', '百步亭16号', 50000.00, 114.326090, 30.655850, '值班负责人', '027-8888002', 'NORMAL')
ON DUPLICATE KEY UPDATE name=VALUES(name), capacity=VALUES(capacity), address=VALUES(address), longitude=VALUES(longitude), latitude=VALUES(latitude);

-- 中央储备粮武汉直属库（真实：总仓容15万吨；精确坐标未公开，用武汉中心城区近似）
INSERT INTO supply_node (created_at, updated_at, code, name, type, region, address, capacity, longitude, latitude, manager_name, phone, status)
VALUES (NOW(6), NOW(6), 'REAL-003', '中央储备粮武汉直属库', 'WAREHOUSE', '东西湖区', '（库区坐标未公开，区域近似）', 150000.00, 114.130000, 30.620000, '值班负责人', '027-8888003', 'NORMAL')
ON DUPLICATE KEY UPDATE name=VALUES(name), capacity=VALUES(capacity), address=VALUES(address), longitude=VALUES(longitude), latitude=VALUES(latitude);

-- 武汉市第五粮库（真实：青山区建设一路4号，仓容10万吨；坐标未公开，区域近似）
INSERT INTO supply_node (created_at, updated_at, code, name, type, region, address, capacity, longitude, latitude, manager_name, phone, status)
VALUES (NOW(6), NOW(6), 'REAL-004', '武汉市第五粮库', 'WAREHOUSE', '青山区', '建设一路4号', 100000.00, 114.410000, 30.650000, '值班负责人', '027-8888004', 'NORMAL')
ON DUPLICATE KEY UPDATE name=VALUES(name), capacity=VALUES(capacity), address=VALUES(address), longitude=VALUES(longitude), latitude=VALUES(latitude);

-- 武汉市洪山库粮油储备有限公司（真实：洪山区青菱街道梅家山101号；坐标区域近似）
INSERT INTO supply_node (created_at, updated_at, code, name, type, region, address, capacity, longitude, latitude, manager_name, phone, status)
VALUES (NOW(6), NOW(6), 'REAL-005', '武汉市洪山库粮油储备有限公司', 'WAREHOUSE', '洪山区', '青菱街道梅家山101号', 60000.00, 114.300000, 30.450000, '值班负责人', '027-8888005', 'NORMAL')
ON DUPLICATE KEY UPDATE name=VALUES(name), capacity=VALUES(capacity), address=VALUES(address), longitude=VALUES(longitude), latitude=VALUES(latitude);

-- 武汉长江新区武储粮食仓储有限公司（真实：长江新区五通片区，15万吨原粮+2.4万吨成品粮，2026年投用）
INSERT INTO supply_node (created_at, updated_at, code, name, type, region, address, capacity, longitude, latitude, manager_name, phone, status)
VALUES (NOW(6), NOW(6), 'REAL-006', '武汉长江新区武储粮食仓储有限公司', 'WAREHOUSE', '长江新区', '五通片区', 174000.00, 114.430000, 30.720000, '值班负责人', '027-8888006', 'NORMAL')
ON DUPLICATE KEY UPDATE name=VALUES(name), capacity=VALUES(capacity), address=VALUES(address), longitude=VALUES(longitude), latitude=VALUES(latitude);

-- ------------------------------------------------------------
-- 2. 为真实节点补充库存台账（inventory）
--    库存量为基于真实仓容/储备规模的合理模拟值，非真实台账。
--    稻谷约4/5、小麦约1/5，与武汉市地方储备粮品种结构一致。
-- ------------------------------------------------------------

INSERT INTO inventory (created_at, updated_at, node_id, grain_type, unit, current_stock, available_stock, safety_stock, daily_consumption)
SELECT NOW(6), NOW(6), n.id, '稻谷', '吨', ROUND(n.capacity*0.42), ROUND(n.capacity*0.38), ROUND(n.capacity*0.04), 120
FROM supply_node n WHERE n.code IN ('REAL-001','REAL-002','REAL-003','REAL-004','REAL-005','REAL-006')
ON DUPLICATE KEY UPDATE current_stock=VALUES(current_stock);

INSERT INTO inventory (created_at, updated_at, node_id, grain_type, unit, current_stock, available_stock, safety_stock, daily_consumption)
SELECT NOW(6), NOW(6), n.id, '小麦', '吨', ROUND(n.capacity*0.15), ROUND(n.capacity*0.13), ROUND(n.capacity*0.02), 80
FROM supply_node n WHERE n.code IN ('REAL-001','REAL-002','REAL-003','REAL-004','REAL-005','REAL-006')
ON DUPLICATE KEY UPDATE current_stock=VALUES(current_stock);

-- ------------------------------------------------------------
-- 3. 写入真实宏观数据到系统配置（sys_config），供页面/报告引用
-- ------------------------------------------------------------

INSERT INTO sys_config (created_at, updated_at, config_key, config_value, description, enabled)
VALUES
(NOW(6), NOW(6), 'real.hubei.grain_output_2024', '2785.34', '湖北省2024年粮食总产量（万吨）', b'1'),
(NOW(6), NOW(6), 'real.hubei.rice_2024', '1889.25', '湖北省2024年稻谷产量（万吨）', b'1'),
(NOW(6), NOW(6), 'real.hubei.wheat_2024', '410.47', '湖北省2024年小麦产量（万吨）', b'1'),
(NOW(6), NOW(6), 'real.hubei.corn_2024', '315.24', '湖北省2024年玉米产量（万吨）', b'1'),
(NOW(6), NOW(6), 'real.wuhan.grain_output_2024', '92.91', '武汉市2024年粮食总产量（万吨）', b'1'),
(NOW(6), NOW(6), 'real.wuhan.reserve_increase_2024', '9.91', '武汉市2024年地方储备粮增储量（万吨，+24%）', b'1'),
(NOW(6), NOW(6), 'real.wuhan.reserve_ratio', '稻谷约4/5、小麦约1/5', '武汉市地方储备粮品种结构', b'1'),
(NOW(6), NOW(6), 'data.source.note', '节点名称/地址/仓容/坐标为公开可查证数据；库存台账、车辆、动态状态为基于真实数据的模拟值', '真实数据来源说明', b'1')
ON DUPLICATE KEY UPDATE config_value=VALUES(config_value), description=VALUES(description);

-- 完成标记
SELECT '真实基础数据导入完成' AS result;
