# -*- coding: utf-8 -*-
"""
Grain Shield 模拟动态数据批量生成（约100条）
- 数据为基于真实节点/线路/规则的合理模拟值，非真实台账。
- 生成 SQL 到 stdout，用 docker exec mysql 执行。
"""
import random
import datetime
import sys
import io

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')
random.seed(20261130)

now = datetime.datetime(2026, 11, 30, 12, 0, 0)

# 12个节点 id: 1..6 模拟 + 7..12 真实
nodes = list(range(1, 13))
# 8条线路 id 1..8；状态：2=CLOSED, 6=CONGESTED, 其余 NORMAL
routes = list(range(1, 9))
route_status = {1: 'NORMAL', 2: 'CLOSED', 3: 'NORMAL', 4: 'NORMAL',
                5: 'NORMAL', 6: 'CONGESTED', 7: 'NORMAL', 8: 'NORMAL'}

lines = []
lines.append("USE grain_shield;")

# ---------- 1. IoT 粮情记录：60 条 ----------
# 12 节点 × 5 条，分布在近 7 天，温度 20~33，湿度 55~90
temp_base = {n: random.uniform(23, 27) for n in nodes}
hum_base = {n: random.uniform(60, 70) for n in nodes}
iot_rows = []
for n in nodes:
    for i in range(5):
        days_ago = random.randint(0, 6)
        hour = random.randint(0, 23)
        t = now - datetime.timedelta(days=days_ago, hours=hour)
        temp = round(temp_base[n] + random.uniform(-1.5, 2.5), 2)
        hum = round(hum_base[n] + random.uniform(-8, 12), 2)
        temp = max(15, min(35, temp))
        hum = max(40, min(95, hum))
        iot_rows.append((t, temp, hum, n))
iot_rows.sort(key=lambda x: x[0])

for t, temp, hum, n in iot_rows:
    ts = t.strftime('%Y-%m-%d %H:%M:%S')
    lines.append(
        f"INSERT INTO iot_grain_data (created_at, updated_at, collected_at, temperature, humidity, node_id) "
        f"VALUES (NOW(6), NOW(6), '{ts}', {temp}, {hum}, {n});"
    )

# ---------- 2. 历史告警：25 条 ----------
# 用现有 5 条规则，分散在近 30 天，含不同状态
alert_defs = [
    # (rule_id, risk_type, level, suggestion, 是否节点型)
    (1, 'INVENTORY', 'HIGH', '核验目标节点库存与日均消耗，必要时转入调度建议分析。', 'node'),
    (2, 'TEMPERATURE', 'HIGH', '立即检查通风降温设备并开展粮情复核。', 'node'),
    (3, 'HUMIDITY', 'MEDIUM', '启动除湿与通风作业，持续观察粮情变化。', 'node'),
    (4, 'TRAFFIC', 'CRITICAL', '核实封闭范围，排除该线路并生成备选运输方案。', 'route'),
    (5, 'WEATHER', 'CRITICAL', '启动极端天气应急响应，核查受影响区域与运输节点。', 'region'),
]
statuses = ['NEW', 'CONFIRMED', 'CLOSED', 'IGNORED', 'ANALYZING']

def alert_code(dt, seq):
    return f"AL{dt.strftime('%Y%m%d%H%M%S')}{seq:02X}"

alert_count = 0
for i in range(25):
    rule_id, rtype, level, sugg, kind = alert_defs[i % 5]
    days_ago = random.randint(0, 29)
    t = now - datetime.timedelta(days=days_ago, hours=random.randint(0, 23))
    node_id = None
    route_id = None
    detail = ""
    if kind == 'node':
        node_id = random.choice(nodes)
        name = "节点" + str(node_id)
        detail = f"节点编号{node_id}触发{rtype}规则，指标超过阈值。"
    elif kind == 'route':
        route_id = random.choice(routes)
        detail = f"运输线路编号{route_id}当前状态异常，可能造成供应链阻断。"
    else:
        detail = "区域发布气象预警，可能影响区域粮食运输与供应。"
    status = random.choices(statuses, weights=[4, 2, 3, 1, 1])[0]
    handled_by = "系统管理员" if status in ('CONFIRMED', 'CLOSED', 'IGNORED') else None
    handled_at = "'" + (t + datetime.timedelta(hours=random.randint(1, 20))).strftime('%Y-%m-%d %H:%M:%S') + "'" if handled_by else "NULL"
    code = alert_code(t, i)
    ts = t.strftime('%Y-%m-%d %H:%M:%S')
    lines.append(
        f"INSERT INTO risk_alert (created_at, updated_at, alarm_time, code, detail, level, risk_type, status, suggestion, node_id, route_id, rule_id, handled_by, handled_at) "
        f"VALUES (NOW(6), NOW(6), '{ts}', '{code}', '{detail}', '{level}', '{rtype}', '{status}', '{sugg}', "
        f"{node_id if node_id else 'NULL'}, {route_id if route_id else 'NULL'}, {rule_id}, "
        f"{('NULL' if not handled_by else chr(39)+handled_by+chr(39))}, {handled_at});"
    )

# ---------- 3. 气象记录：8 条 ----------
regions = ['武汉市江夏区', '武汉市黄陂区', '武汉市东西湖区', '武汉市青山区', '武汉市洪山区', '武汉市蔡甸区']
disasters = ['暴雨', '大风', '高温', '雷电', '寒潮', '大雾']
for i in range(8):
    t = now - datetime.timedelta(days=random.randint(0, 20), hours=random.randint(0, 23))
    region = random.choice(regions)
    disaster = random.choice(disasters)
    level = random.choice(['蓝色', '黄色', '橙色', '红色'])
    rain = round(random.uniform(0, 120), 1) if disaster == '暴雨' else None
    wind = random.choice(['3级', '5级', '7级', '9级'])
    ts = t.strftime('%Y-%m-%d %H:%M:%S')
    lines.append(
        f"INSERT INTO weather_data (created_at, updated_at, region, disaster_type, warning_level, rainfall, wind_level, published_at) "
        f"VALUES (NOW(6), NOW(6), '{region}', '{disaster}', '{level}', {rain if rain is not None else 'NULL'}, '{wind}', '{ts}');"
    )

# ---------- 4. 交通记录：7 条 ----------
for i in range(7):
    rid = random.choice(routes)
    t = now - datetime.timedelta(days=random.randint(0, 14), hours=random.randint(0, 23))
    status = random.choices(['NORMAL', 'CONGESTED', 'CLOSED'], weights=[6, 3, 1])[0]
    cong = {'NORMAL': '畅通', 'CONGESTED': '拥堵', 'CLOSED': '封闭'}[status]
    road = f"线路{rid}"
    ts = t.strftime('%Y-%m-%d %H:%M:%S')
    lines.append(
        f"INSERT INTO traffic_data (created_at, updated_at, route_id, road_name, status, congestion_level, recorded_at) "
        f"VALUES (NOW(6), NOW(6), {rid}, '{road}', '{status}', '{cong}', '{ts}');"
    )

print("\n".join(lines))
