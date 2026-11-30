import argparse,datetime,json,time,urllib.request,urllib.error,os
from pathlib import Path
from decimal import Decimal
PREFIX='DEMO26';TODAY=datetime.date.today()
def main():
 p=argparse.ArgumentParser(description='追加四品种综合演示数据；不会清空数据库')
 p.add_argument('--base',default='http://127.0.0.1:8080');p.add_argument('--output',required=True);args=p.parse_args()
 out=Path(args.output);out.mkdir(parents=True,exist_ok=True)
 statefile=out/'checkpoint.json';state=json.loads(statefile.read_text(encoding='utf-8')) if statefile.exists() else {}
 token='';calls=0;started=time.time()
 def save():
  tmp=statefile.with_suffix('.tmp');tmp.write_text(json.dumps(state,ensure_ascii=False),encoding='utf-8');os.replace(tmp,statefile)
 def req(method,path,body=None):
  nonlocal calls
  headers={'Content-Type':'application/json'}
  if token:headers['Authorization']='Bearer '+token
  data=None if body is None else json.dumps(body,ensure_ascii=False).encode()
  request=urllib.request.Request(args.base+'/api'+path,data=data,headers=headers,method=method);t=time.time()
  try:
   with urllib.request.urlopen(request,timeout=90) as r:status=r.status;raw=r.read()
  except urllib.error.HTTPError as e:status=e.code;raw=e.read()
  calls+=1;value=json.loads(raw)
  with (out/'requests.jsonl').open('a',encoding='utf-8') as f:
   f.write(json.dumps(dict(time=datetime.datetime.now().isoformat(),method=method,path=path,input={k:('***' if k=='password' else v) for k,v in (body or {}).items()},status=status,durationMs=round((time.time()-t)*1000)),ensure_ascii=False)+'\n')
  if status!=200:raise RuntimeError(str(status)+' '+path+' '+str(value))
  return value['data']
 def op(key,method,path,body):
  old=state.get(key)
  if old and old['status']=='DONE':return old.get('result')
  if old:raise RuntimeError('上次操作结果未确认，停止避免重复写入：'+key+'；查看requests.jsonl和数据库后处理。')
  state[key]={'status':'RUNNING','path':path,'input':body};save()
  result=req(method,path,body);state[key]={'status':'DONE','result':result};save();return result
 token=req('POST','/auth/login',{'username':'admin','password':'admin123'})['token']
 beforefile=out/'before.json'
 if not beforefile.exists():beforefile.write_text(json.dumps(req('GET','/warehouse/overview'),ensure_ascii=False,indent=2),encoding='utf-8')
 nodes=req('GET','/nodes');bycode={n['code']:n for n in nodes}
 ws=[bycode[c] for c in ['WH-001','WH-002','WH-003'] if c in bycode]
 if len(ws)!=3:raise RuntimeError('需要确认三个实际粮库节点，未假设未知编码。')
 existing=req('GET','/warehouse/rooms');existing={r['code']:r for r in existing}
 grains=req('GET','/warehouse/grains');gs={g['code']:g for g in grains}
 assert set(gs)=={'PADDY','WHEAT','CORN','RICE'},'必须保持四种粮食'
 gids=list(gs.values());rooms=[];ledger={};catalog=[]
 for wi,w in enumerate(ws):
  for ri in range(20):
   code=f'{PREFIX}-{w["code"].replace("-","")}-{ri+1:02d}'
   body=dict(code=code,name=f'演示{wi+1}区{ri+1:02d}号仓',warehouseId=w['id'],capacity=400 if ri==19 else 3000,maxTemperature=30,maxHumidity=75)
   r=op('ROOM:'+code,'POST','/warehouse/rooms',body) if code not in existing else existing[code]
   rooms.append((wi,ri,r));rid=r['id'];full=ri==19
   for gi,g in enumerate(gids):
    group=(ri+gi)%6
    total=Decimal(100 if full or group==0 else [100,240,300,400,500,600][group])
    final=Decimal(100 if full else [0,60,100,200,320,450][group])
    base=f'{PREFIX}:{wi}:{ri}:{g["code"]}'
    # Each inventory increase goes through the application transaction.
    for bi,(days,fraction) in enumerate(zip([360,150,45,5],['0.1','0.2','0.3','0.4'])):
     q=(total*Decimal(fraction)).quantize(Decimal('.01'));production=[730,400,180,14][bi]
     body=dict(roomId=rid,grainId=g['id'],quantity=str(q),businessDate=str(TODAY-datetime.timedelta(days=days)),productionDate=str(TODAY-datetime.timedelta(days=production)),batchNo=f'{PREFIX}-{wi}-{ri:02d}-{g["code"]}-{bi+1}',requestKey=base+f':R{bi}',remark='演示生成｜分期入库、生产批次与库龄样本')
     op(base+f':R{bi}','POST','/warehouse/receipts',body)
    for status in ['REJECT','PENDING']:
     body=dict(roomId=rid,grainId=g['id'],quantity='5.00',businessDate=str(TODAY),requestKey=base+':'+status,remark='演示生成｜'+('待审批；空仓样本可演示审批时库存不足' if status=='PENDING' and group==0 and not full else ('待审批' if status=='PENDING' else '驳回单据样本')))
     doc=op(base+':'+status,'POST','/warehouse/outbounds',body)
     if status=='REJECT':op(base+':REJECT:DECISION','POST',f'/warehouse/outbounds/{doc["id"]}/decision',dict(decision='REJECT',note='演示生成｜申请资料需补充，驳回且不扣库存'))
    delta=total-final
    if delta:
     for ai in range(2):
      body=dict(roomId=rid,grainId=g['id'],quantity=str((delta/2).quantize(Decimal('.01'))),businessDate=str(TODAY-datetime.timedelta(days=3-ai*2)),requestKey=base+f':A{ai}',remark='演示生成｜已审批出库，按先进先出扣减')
      doc=op(base+f':A{ai}','POST','/warehouse/outbounds',body)
      op(base+f':A{ai}:APPROVE','POST',f'/warehouse/outbounds/{doc["id"]}/decision',dict(decision='APPROVE',note='演示生成｜数量和批次符合要求'))
    minimum=Decimal(0 if group==0 and ri%2==0 else 10 if group==0 else 100 if group in [1,2] else 80)
    op(base+':THRESHOLD','PUT','/warehouse/thresholds',dict(roomId=rid,grainId=g['id'],minStock=str(minimum)))
    ledger[(rid,g['id'])]=final
    catalog.append(dict(roomId=rid,grainId=g['id'],group=group,full=full,initialExpected=str(final),minStock=str(minimum)))
   # Five readings create high/normal/boundary/recovery scenarios with honest server timestamps.
   patterns=[(24,60),(32,82),(30,75),(27,66),[(24,60),(32,65),(25,82),(33,85),(30,75),(24,60)][ri%6]]
   for ti,(temp,hum) in enumerate(patterns):
    op(f'ENV:{rid}:{ti}','POST','/warehouse/readings',dict(roomId=rid,temperature=temp,humidity=hum))
  print('WAREHOUSE_READY',w['code'],'rooms',len(rooms),'requests',calls,flush=True)
 for i in range(120):
  wi=i%3;g=gids[i%4];gid=g['id']
  candidates=[r for a,b,r in rooms if a==wi and b!=19 and (b+gids.index(g))%6>=3]
  destinations=[r for a,b,r in rooms if a==(wi+1)%3 and b!=19 and (b+gids.index(g))%6>=3]
  source=candidates[(i//3)%len(candidates)];target=destinations[(i//7)%len(destinations)];q=Decimal(i%5+1)
  assert ledger[source['id'],gid]>=q
  key=f'{PREFIX}:TRANSFER:{i:03d}'
  op(key,'POST','/warehouse/transfers',dict(sourceRoomId=source['id'],targetRoomId=target['id'],grainId=gid,quantity=str(q),businessDate=str(TODAY),requestKey=key,remark='演示生成｜跨粮库调拨，保留原批次及生产日期'))
  ledger[source['id'],gid]-=q;ledger[target['id'],gid]+=q
 # Align synthetic stock and aggregate room capacity with the existing depot capacities.
 for wi,ri,r in rooms:
  if ri==19:continue
  for gi,g in enumerate(gids):
   group=(ri+gi)%6
   if group<3:continue
   target=Decimal({3:100,4:130,5:160}[group]);q=ledger[r['id'],g['id']]-target
   assert q>0
   key=f'{PREFIX}:PLAN:{wi}:{ri}:{g["code"]}'
   doc=op(key,'POST','/warehouse/outbounds',dict(roomId=r['id'],grainId=g['id'],quantity=str(q),businessDate=str(TODAY),requestKey=key,remark='演示生成｜计划发货，使仓容利用与粮库规模匹配'))
   op(key+':APPROVE','POST',f'/warehouse/outbounds/{doc["id"]}/decision',dict(decision='APPROVE',note='演示生成｜计划发货审核通过'))
   ledger[r['id'],g['id']]=target
 oldOverview=json.loads(beforefile.read_text(encoding='utf-8'))
 for wi,w in enumerate(ws):
  groupRooms=[(ri,r) for a,ri,r in rooms if a==wi]
  used=sum(ledger[r['id'],g['id']] for _,r in groupRooms for g in gids)
  originalCap=sum(Decimal(str(r['capacity'])) for r in oldOverview['rooms'] if r['warehouseId']==w['id'])
  spare=Decimal(str(w['capacity']))-originalCap-used
  assert spare>=0,('演示容量超过粮库可用空间',w['name'],spare)
  margin=min(Decimal(50),(spare/19).quantize(Decimal('1'),rounding='ROUND_FLOOR'))
  for ri,r in groupRooms:
   qty=sum(ledger[r['id'],g['id']] for g in gids)
   cap=Decimal(400) if ri==19 else qty+margin
   op('FINALCAP:'+str(r['id']),'PUT',f'/warehouse/rooms/{r["id"]}',dict(code=r['code'],name=r['name'],warehouseId=w['id'],capacity=str(cap),maxTemperature=30,maxHumidity=75))

 print('VERIFYING',args.base,flush=True)
 t=time.time();after=req('GET','/warehouse/overview');overviewMs=round((time.time()-t)*1000)
 (out/'after.json').write_text(json.dumps(after,ensure_ascii=False,indent=2),encoding='utf-8')
 before=json.loads(beforefile.read_text(encoding='utf-8'));oldRooms={r['id'] for r in before['rooms']}
 for name in ['rooms','grains','batches','movements','outbounds','transfers','readings']:
  indexed={v['id']:v for v in after[name]}
  assert all(indexed.get(v['id'])==v for v in before[name]),'原有记录变化：'+name
 for s in after['stocks']:
  pair=(s['roomId'],s['grainId']);qty=Decimal(str(s['quantity']))
  moves=sum((Decimal(str(m['delta'])) for m in after['movements'] if (m['roomId'],m['grainId'])==pair),Decimal(0))
  batches=sum((Decimal(str(m['remaining'])) for m in after['batches'] if (m['roomId'],m['grainId'])==pair),Decimal(0))
  assert qty==moves==batches,('三账不一致',pair,qty,moves,batches)
  if pair in ledger:assert qty==ledger[pair],('生成模型不一致',pair)
 for r in after['rooms']:
  used=sum(Decimal(str(s['quantity'])) for s in after['stocks'] if s['roomId']==r['id'])
  assert used<=Decimal(str(r['capacity'])),('超过库容',r)
 assert len(after['grains'])==4
 statuses={v:sum(o['status']==v for o in after['outbounds']) for v in ['PENDING','APPROVED','REJECTED']}
 datasetRooms={r['id'] for _,_,r in rooms};sample=[s for s in after['stocks'] if s['roomId'] in datasetRooms]
 report=dict(result='PASS',base=args.base,namespace=PREFIX,date=str(TODAY),counts={k:len(after[k]) for k in ['rooms','grains','stocks','batches','movements','outbounds','transfers','readings','alerts']},outboundStatuses=statuses,addedRooms=len(rooms),scenarios=dict(zero=sum(s['quantity']==0 for s in sample),low=sum(s['low'] for s in sample),equalThreshold=sum(Decimal(str(s['quantity']))==Decimal(str(s['minStock'])) for s in sample),fullRooms=3,temperature=sum(a['type']=='TEMPERATURE' for a in after['alerts']),humidity=sum(a['type']=='HUMIDITY' for a in after['alerts'])),consistency='库存=流水合计=批次余额；所有仓房不超容；原有记录不变',overviewMs=overviewMs,requests=calls,elapsedSeconds=round(time.time()-started,2),totalQuantity=after['summary']['quantity'])
 (out/'result.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
 print(json.dumps(report,ensure_ascii=True,indent=2),flush=True)
if __name__=='__main__':main()
