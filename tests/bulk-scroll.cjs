const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const fs=require('fs'),path=require('path'),assert=require('assert');
(async()=>{
 const base=process.env.ERP_BASE||'http://127.0.0.1:18090';
 const out=process.env.ERP_QA_OUT||path.join(__dirname,'results','scroll');
 fs.mkdirSync(out,{recursive:true});const rows=[],errors=[];
 const browser=await chromium.launch({headless:true,...(process.env.CHROME_PATH?{executablePath:process.env.CHROME_PATH}:{})});
 const page=await browser.newPage({viewport:{width:1440,height:960}});page.setDefaultTimeout(20000);page.on('pageerror',e=>errors.push(e.message));
 const login=await page.request.post(base+'/api/auth/login',{data:{username:'admin',password:'admin123'}});assert.equal(login.status(),200);const auth=(await login.json()).data;
 await page.goto(base+'/login');await page.evaluate(a=>{localStorage.setItem('grain_token',a.token);localStorage.setItem('grain_user',JSON.stringify(a.user))},auth);
 async function goto(route){const t=Date.now();const request=page.waitForResponse(r=>r.url().includes('/api/warehouse/overview')&&r.status()===200).catch(()=>null);await page.goto(base+route);const ready=await request;assert(ready,'后端未返回数据');await page.locator('.el-loading-mask').waitFor({state:'hidden'}).catch(()=>{});await page.waitForTimeout(350);return Date.now()-t}
 async function inspect(name,tableIndex=0){
  const table=page.locator('.el-table:visible').nth(tableIndex);await table.waitFor();
  const wrap=table.locator('.el-table__body-wrapper .el-scrollbar__wrap').first();
  const size=await wrap.evaluate(e=>({clientHeight:e.clientHeight,scrollHeight:e.scrollHeight,rowCount:e.querySelectorAll('tbody tr').length}));
  assert(size.rowCount>=20,name+': 行数不足 '+JSON.stringify(size));assert(size.scrollHeight>size.clientHeight+100,name+': 未形成滚动条 '+JSON.stringify(size));
  await wrap.hover();await page.mouse.wheel(0,650);await page.waitForTimeout(180);
  const wheelTop=await wrap.evaluate(e=>e.scrollTop);assert(wheelTop>0,name+'鼠标滚轮未推动表内数据');
  await wrap.evaluate(e=>e.scrollTop=0);await table.hover();
  const thumb=table.locator('.el-scrollbar__bar.is-vertical .el-scrollbar__thumb').first();let bb=await thumb.boundingBox();let dragged=false;
  if(bb&&bb.height>0){await page.mouse.move(bb.x+bb.width/2,bb.y+bb.height/2);await page.mouse.down();await page.mouse.move(bb.x+bb.width/2,bb.y+bb.height/2+110,{steps:12});await page.mouse.up();await page.waitForTimeout(120);dragged=(await wrap.evaluate(e=>e.scrollTop))>0}
  assert(dragged,name+'滚动条拖动未生效');
  await wrap.evaluate(e=>e.scrollTop=e.scrollHeight);const end=await wrap.evaluate(e=>({scrollTop:e.scrollTop,clientHeight:e.clientHeight,scrollHeight:e.scrollHeight}));assert(end.scrollTop+end.clientHeight>=end.scrollHeight-2);
  await page.screenshot({path:path.join(out,name+'.png'),fullPage:true});
  const result={name,result:'PASS',...size,wheelTop,thumbDrag:dragged,bottomReached:true};rows.push(result);console.log(name,'PASS',size.rowCount,'rows');fs.writeFileSync(path.join(out,'results.json'),JSON.stringify({base,rows,errors},null,2));return result;
 }
 await goto('/warehouse');await inspect('工作台审批',0);await inspect('工作台预警',1);
 await goto('/warehouse/documents');await inspect('出库审批');
 for(const [name,label] of [['入库记录','入库记录'],['调拨记录','调拨记录'],['全部流水','全部流水']]){await page.getByRole('tab',{name:label,exact:true}).click();await inspect(name)}
 for(const [name,route] of [['库存台账','/warehouse/inventory'],['批次库龄','/warehouse/batches'],['温湿度监测','/warehouse/environment'],['统计报表','/warehouse/reports'],['仓房档案','/warehouse/settings']]){let ms=await goto(route);let r=await inspect(name);r.loadMs=ms}
 await page.goto(base+'/logs');await page.locator('.el-table__body tr').nth(20).waitFor();await inspect('后台日志');
 await goto('/warehouse/inventory');const selects=page.locator('.filters .el-select');await selects.nth(1).locator('.el-select__wrapper').click();await page.getByRole('option').first().waitFor();assert.equal(await page.getByRole('option').count(),4);await page.keyboard.press('Escape');
 rows.push({name:'保留四品种',result:'PASS',grains:4});assert.deepEqual(errors,[]);
 fs.writeFileSync(path.join(out,'results.json'),JSON.stringify({base,rows,errors},null,2));
 await browser.close();console.log('PASS',rows.length,'scroll/interaction checks');
})().catch(e=>{console.error(e);process.exit(1)});
