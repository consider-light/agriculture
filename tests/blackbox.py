import os,json,urllib.request,urllib.error,datetime,uuid,time,subprocess,csv,traceback
from pathlib import Path
ROOT=Path(os.getenv('GRAIN_TEST_OUTPUT',str(Path(__file__).resolve().parent)))
OUT=ROOT/'results'/'blackbox';OUT.mkdir(parents=True,exist_ok=True)
BASE=os.getenv('GRAIN_TEST_URL','http://127.0.0.1:18082')+'/api'
assert ':8080/' not in BASE, '禁止连接正式业务端口执行写入测试'
tokens={};calls=[];cases=[]
TODAY=datetime.date.today();DAY=str(TODAY)
def req(who,method,path,body=None,code=200):
    data=None if body is None else json.dumps(body,ensure_ascii=False).encode()
    headers={'Content-Type':'application/json'}
    if who:headers['Authorization']='Bearer '+tokens[who]
    r=urllib.request.Request(BASE+path,data=data,headers=headers,method=method)
    try:
        with urllib.request.urlopen(r,timeout=40) as response:status=response.status;raw=response.read()
    except urllib.error.HTTPError as e:status=e.code;raw=e.read()
    value=json.loads(raw) if raw[:1] in [b'{',b'['] else raw.decode('utf-8-sig')
    safe={'status':status,'method':method,'path':path,'input':{k:('***' if k=='password' else v) for k,v in (body or {}).items()},'response':value if not path.startswith('/auth/login') else {'success':status==200}}
    calls.append(safe)
    assert status==code,f'{method} {path}: expected {code}, got {status}: {raw[:300]!r}'
    if isinstance(value,dict) and 'data' in value:return value['data']
    return value
def test(id,scenario,expected,fn):
    first=len(calls)
    try:actual=fn();result='PASS'
    except Exception as e:actual=str(e);result='FAIL';traceback.print_exc()
    cases.append(dict(id=id,scenario=scenario,expected=expected,actual=actual,result=result,requestIndexes=list(range(first,len(calls)))))
    print(id,result,str(actual)[:200],flush=True)
def key():return str(uuid.uuid4())
def stock(r):return float(req('admin','GET',f'/warehouse/stocks?roomId={r}&grainId={gid}')[0]['quantity'])
def room(warehouse,cap='100'):
    return req('admin','POST','/warehouse/rooms',dict(code='BB'+key()[:12],name='黑盒测试仓',warehouseId=warehouse,capacity=cap,maxTemperature=30,maxHumidity=75))['id']
def receipt(r,q,lot=None,**overrides):
    b=dict(roomId=r,grainId=gid,quantity=q,businessDate=DAY,productionDate=str(TODAY-datetime.timedelta(days=40)),batchNo=lot or 'BBLOT-'+key(),requestKey=key(),remark='独立黑盒验收')
    b.update(overrides);return b
def outbound(r,q):
    return req('node','POST','/warehouse/outbounds',dict(roomId=r,grainId=gid,quantity=q,businessDate=DAY,requestKey=key()))
def decision(id,who='admin',value='APPROVE',code=200):
    return req(who,'POST',f'/warehouse/outbounds/{id}/decision',dict(decision=value,note='验收审批'),code)
for _ in range(90):
    try:
        with urllib.request.urlopen(BASE.removesuffix('/api')+'/actuator/health',timeout=2) as r:
            if r.status==200:break
    except Exception:time.sleep(1)
for user,pw in [('admin','admin123'),('node','node123'),('dispatcher','dispatch123')]:
    for attempt in range(30):
        try:
            tokens[user]=req(None,'POST','/auth/login',dict(username=user,password=pw))['token']
            break
        except AssertionError:
            if attempt==29:raise
            time.sleep(1)

initial=req('admin','GET','/warehouse/overview')
gid=next(g['id'] for g in initial['grains'] if g['code']=='PADDY')
a=initial['rooms'][0]['warehouseId'];b=next(r['warehouseId'] for r in initial['rooms'] if r['warehouseId']!=a)
source=room(a);target=room(b)
def catalog():
    names=[g['name'] for g in initial['grains']]
    assert set(names)=={'稻谷','小麦','玉米','大米'} and len(names)==4
    return names
test('BB01','四种初始粮食品种','仅稻谷、小麦、玉米、大米',catalog)
def auth():
    req(None,'GET','/warehouse/overview',code=403)
    req(None,'POST','/auth/login',dict(username='admin',password='wrong'),401)
    return '未登录403；错误密码401'
test('BB02','未登录及错误密码','403/401',auth)
def roles():
    req('node','POST','/warehouse/grains',dict(code='BAD',name='越权',unit='吨'),403)
    req('node','POST','/warehouse/receipts',receipt(target,'1'),403)
    req('dispatcher','POST','/warehouse/receipts',receipt(source,'1'),403)
    req('node','GET',f'/warehouse/stocks?roomId={target}',code=403)
    return '档案维护、跨仓读写、只读角色写入均被后端拒绝'
test('BB03','后端角色与所属粮库权限','4次403',roles)
def normal():
    body=receipt(source,'20','BB-INITIAL');one=req('node','POST','/warehouse/receipts',body);two=req('node','POST','/warehouse/receipts',body)
    assert one['id']==two['id'] and stock(source)==20
    ms=req('admin','GET',f'/warehouse/movements?roomId={source}&grainId={gid}')
    bs=req('admin','GET',f'/warehouse/batches?roomId={source}&grainId={gid}')
    assert len(ms)==1 and sum(float(v['remaining']) for v in bs)==20 and one['operator']=='node'
    body['quantity']='21';req('node','POST','/warehouse/receipts',body,400)
    return '库存=批次余额=流水合计=20吨；重复提交只记1笔；操作人来自登录账号'
test('BB04','入库三账一致、幂等及操作人','20吨，1笔流水',normal)
def invalid():
    for q in ['0','-1','0.001','1000000000']:req('node','POST','/warehouse/receipts',receipt(source,q),400)
    req('node','POST','/warehouse/receipts',receipt(source,'1',businessDate=str(TODAY+datetime.timedelta(days=1))),400)
    assert stock(source)==20
    return '非法数量4种、未来日期均400；库存仍20吨'
test('BB05','非法数量和日期','全部拒绝且库存不变',invalid)
def insufficient():
    req('node','POST','/warehouse/outbounds',dict(roomId=source,grainId=gid,quantity=21,businessDate=DAY,requestKey=key()),400)
    assert stock(source)==20
    return '库存20吨申请21吨被拒绝'
test('BB06','库存不足','400且库存20吨',insufficient)
def approve():
    req('admin','PUT','/warehouse/thresholds',dict(roomId=source,grainId=gid,minStock=15))
    v=outbound(source,6);assert stock(source)==20
    decision(v['id'],'node',code=403);decision(v['id']);decision(v['id'])
    assert stock(source)==14
    s=req('node','GET',f'/warehouse/stocks?roomId={source}&grainId={gid}')[0];assert s['low']
    return '申请时20吨；审批后14吨；重复审批不再扣减；低于15吨预警'
test('BB07','审批、重复审批与最低库存','20→14吨，预警',approve)
def replenish():
    req('node','POST','/warehouse/receipts',receipt(source,1))
    s=req('node','GET',f'/warehouse/stocks?roomId={source}&grainId={gid}')[0]
    assert s['quantity']==15 and s['low']==False
    return '补至15吨，恰好等于阈值，预警解除'
test('BB08','阈值相等与补货解除','15吨，无低库存预警',replenish)
def reject():
    v=outbound(source,1);decision(v['id'],value='REJECT');decision(v['id'],value='APPROVE',code=400);assert stock(source)==15
    return '驳回不扣减；不可将已驳回单改为通过'
test('BB09','出库驳回','15吨，状态REJECTED',reject)
def transfer():
    body=dict(sourceRoomId=source,targetRoomId=target,grainId=gid,quantity=5,businessDate=DAY,requestKey=key())
    req('node','POST','/warehouse/transfers',body,403)
    one=req('admin','POST','/warehouse/transfers',body);two=req('admin','POST','/warehouse/transfers',body)
    assert one['id']==two['id'] and stock(source)==10 and stock(target)==5
    batches=req('admin','GET',f'/warehouse/batches?roomId={target}')
    assert batches[0]['batchNo']=='BB-INITIAL' and batches[0]['ageDays']==40
    return '跨粮库调拨后10+5=15吨；原批次、生产日期保留；重复不重复记账'
test('BB10','多粮库调拨、幂等、批次库龄','源10吨/目标5吨，总量守恒',transfer)
def capacity():
    tiny=room(b,'1');req('admin','POST','/warehouse/receipts',receipt(tiny,1))
    req('admin','POST','/warehouse/receipts',receipt(tiny,'.01'),400)
    req('admin','POST','/warehouse/transfers',dict(sourceRoomId=source,targetRoomId=tiny,grainId=gid,quantity=1,businessDate=DAY,requestKey=key()),400)
    assert stock(tiny)==1 and stock(source)==10
    return '库容1吨可恰好入满；超容入库和调拨拒绝，源库存不变'
test('BB11','库容边界与调拨回滚','目标1吨，源10吨',capacity)
def environment():
    for t,h,expected in [(30,75,0),(30.01,75.01,2),(25,60,0)]:
        req('node','POST','/warehouse/readings',dict(roomId=source,temperature=t,humidity=h))
        alarms=req('node','GET','/warehouse/alerts')
        count=sum(1 for x in alarms if x['roomId']==source and x['type'] in ['TEMPERATURE','HUMIDITY'])
        assert count==expected,(t,h,count,expected)
    req('node','POST','/warehouse/readings',dict(roomId=source,temperature=81,humidity=60),400)
    return '等于上限无警报；双超限2项；恢复后0项；81℃输入拒绝'
test('BB12','温湿度阈值与解除','0→2→0项预警',environment)
def report():
    query=f'?roomId={source}&grainId={gid}&start={DAY}&end={DAY}'
    row=req('node','GET','/warehouse/reports'+query)[0]
    assert float(row['inbound'])==21 and float(row['outbound'])==11 and float(row['closing'])==10
    text=req('node','GET','/warehouse/reports/export'+query)
    (OUT/'export.csv').write_text(text,encoding='utf-8-sig')
    assert text.startswith('粮库,仓房') and '10.00' in text
    req('admin','GET','/warehouse/reports?start=2026-12-01&end=2026-01-01',code=400)
    return '本期入21、出11、期末10吨；CSV中文可读且与页面一致'
test('BB13','日期、仓房、品种查询和报表导出','21-11=10吨，CSV一致',report)
def equality():
    all=req('admin','GET','/warehouse/overview')
    for s in all['stocks']:
        ms=sum(float(m['delta']) for m in all['movements'] if m['roomId']==s['roomId'] and m['grainId']==s['grainId'])
        bs=sum(float(m['remaining']) for m in all['batches'] if m['roomId']==s['roomId'] and m['grainId']==s['grainId'])
        assert abs(ms-float(s['quantity']))<.00001 and abs(bs-ms)<.00001
    return f"{len(all['stocks'])}个仓房×品种组合均满足库存=流水合计=批次余额"
test('BB14','全账套三账一致性','每个组合均一致',equality)
def restart():
    before=req('admin','GET','/warehouse/overview')
    subprocess.run(['docker','restart',os.getenv('GRAIN_TEST_CONTAINER','agriculture-test-backend')],check=True,capture_output=True)
    ready=False
    for i in range(100):
        try:
            after=req('admin','GET','/warehouse/overview')
            ready=True;break
        except Exception:time.sleep(1)
    assert ready,'重启后服务未恢复'
    for k in ['rooms','grains','stocks','batches','movements','outbounds','transfers','readings','alerts']:
        assert json.dumps(before[k],sort_keys=True)==json.dumps(after[k],sort_keys=True),k+'重启前后变化'
    (OUT/'restart_before.json').write_text(json.dumps(before,ensure_ascii=False,indent=2),encoding='utf-8')
    (OUT/'restart_after.json').write_text(json.dumps(after,ensure_ascii=False,indent=2),encoding='utf-8')
    return '真实重启独立容器；9类业务数据完全一致；原JWT仍可访问'
test('BB15','持久化及重启恢复','9类业务数据一致',restart)
(OUT/'cases.json').write_text(json.dumps(cases,ensure_ascii=False,indent=2),encoding='utf-8')
(OUT/'http_trace.json').write_text(json.dumps(calls,ensure_ascii=False,indent=2),encoding='utf-8')
with (OUT/'cases.csv').open('w',encoding='utf-8-sig',newline='') as f:
    w=csv.DictWriter(f,fieldnames=['id','scenario','expected','actual','result']);w.writeheader();w.writerows({k:v for k,v in c.items() if k!='requestIndexes'} for c in cases)
print('TOTAL',len(cases),'PASS',sum(c['result']=='PASS' for c in cases))
raise SystemExit(any(c['result']!='PASS' for c in cases))
