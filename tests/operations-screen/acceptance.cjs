const moduleName=process.env.PLAYWRIGHT_MODULE||require.resolve('playwright',{paths:[require('path').resolve(__dirname,'..'),require('path').resolve(__dirname,'../../frontend')]});
const {chromium}=require(moduleName);
const fs=require('fs'),path=require('path'),assert=require('assert/strict');
const base=process.env.OPS_BASE||'http://127.0.0.1:8088';
const out=process.env.OPS_OUT||path.resolve(__dirname,'../../artifacts/operations-screen');
fs.mkdirSync(out,{recursive:true});
(async()=>{
 const browser=await chromium.launch({headless:true,...(process.env.CHROME_PATH?{executablePath:process.env.CHROME_PATH}:{})});
 const context=await browser.newContext({viewport:{width:1920,height:1080}});
 const login=await context.request.post(base+'/api/auth/login',{data:{username:'admin',password:'admin123'}});
 const auth=(await login.json()).data;
 assert.ok(auth?.token,'Login returns a real token');
 await context.addInitScript(({token,user})=>{localStorage.setItem('grain_token',token);localStorage.setItem('grain_user',JSON.stringify(user))},auth);
 const data={};
 for(const [key,url] of Object.entries({alerts:'alerts',plans:'dispatch',nodes:'nodes',routes:'routes',inventories:'inventories',vehicles:'vehicles'})){
  const r=await context.request.get(base+'/api/'+url,{headers:{Authorization:'Bearer '+auth.token}});
  data[key]=(await r.json()).data;assert.ok(Array.isArray(data[key]));
 }
 fs.writeFileSync(path.join(out,'business-records.json'),JSON.stringify(data,null,2));
 const page=await context.newPage(),errors=[],results=[];
 page.on('pageerror',e=>errors.push(e.message));
 const check=(name,actual)=>{results.push({name,pass:!!actual});assert.ok(actual,name)};
 const active=a=>!['CLOSED','IGNORED'].includes(a.status);
 for(const mode of ['alerts','dispatch']){
  await page.goto(base+'/screen/'+mode);
  await page.waitForSelector('.ops-record',{timeout:60000});
  await page.waitForFunction(()=>!document.querySelector('.ops-tools')?.textContent.includes('连接中'));
  await page.waitForTimeout(3500);
  check(mode+' four core entries',await page.locator('nav[aria-label="核心板块导航"] a').count()===4);
  check(mode+' real row count',await page.locator('.ops-record').count()===(mode==='alerts'?data.alerts.length:data.plans.length));
  const metrics=await page.locator('.ops-kpis strong').allTextContents();
  const expected=mode==='alerts'?data.alerts.filter(active).length:data.plans.filter(p=>['DRAFT','ADJUSTED'].includes(p.status)).length;
  check(mode+' first KPI matches API',Number(metrics[0].replaceAll(',',''))===expected);
  const affected=new Set(data.alerts.filter(active).flatMap(a=>a.nodeId?[a.nodeId]:data.routes.filter(r=>String(r.id)===String(a.routeId)).flatMap(r=>[r.startNodeId,r.endNodeId])));
  const expectedAll=mode==='alerts'?[expected,data.alerts.filter(a=>active(a)&&['CRITICAL','HIGH'].includes(a.level)).length,affected.size,data.alerts.filter(a=>a.status==='CLOSED').length]:[expected,data.plans.filter(p=>['DRAFT','ADJUSTED'].includes(p.status)).reduce((s,p)=>s+Number(p.suggestedQuantity),0),data.inventories.reduce((s,i)=>s+Math.max(0,Number(i.safetyStock)-Number(i.availableStock)),0),data.plans.filter(p=>p.status==='COMPLETED').length];
  check(mode+' all four KPIs match independent API calculation',metrics.every((v,i)=>Number(v.replaceAll(',',''))===expectedAll[i]));
  check(mode+' ECharts rendered',await page.locator('.ops-chart canvas').count()>0);
  check(mode+' native map rendered',await page.locator('.maplibregl-canvas').count()===1);
  check(mode+' business legend has no simulated vehicle label',!(await page.locator('.map-legend').innerText()).includes('仿真车辆'));
  for(const size of [{width:1920,height:1080},{width:1440,height:900},{width:1366,height:768},{width:390,height:844}]){
   await page.setViewportSize(size);await page.waitForTimeout(1200);
   const layout=await page.evaluate(()=>({
    horizontal:document.documentElement.scrollWidth>innerWidth+1,
    vertical:document.documentElement.scrollHeight>innerHeight+2,
    headers:[...document.querySelectorAll('.ops-panel>header')].filter(e=>e.scrollWidth>e.clientWidth+2).map(e=>e.textContent),
    panels:[...document.querySelectorAll('.ops-panel')].map(e=>({width:e.clientWidth,height:e.clientHeight}))
   }));
   check(mode+' '+size.width+' no page horizontal overflow',!layout.horizontal);
   if(size.width>=1366)check(mode+' '+size.width+' fits viewport vertically',!layout.vertical);
   check(mode+' '+size.width+' headings fit',layout.headers.length===0);
   check(mode+' '+size.width+' nonzero panels',layout.panels.every(p=>p.width>0&&p.height>0));
   const spacing=await page.evaluate(()=>{
    const action=document.querySelector('.ops-detail-action')?.getBoundingClientRect();
    const panel=document.querySelector('.ops-detail')?.getBoundingClientRect();
    const legend=document.querySelector('.map-legend')?.getBoundingClientRect();
    const attribution=document.querySelector('.maplibregl-ctrl-attrib')?.getBoundingClientRect();
    return {actionVisible:!!action&&action.top>=panel.top&&action.bottom<=panel.bottom,legendClear:!!legend&&!!attribution&&legend.bottom<=attribution.top};
   });
   check(mode+' '+size.width+' action remains inside detail panel',spacing.actionVisible);
   check(mode+' '+size.width+' map legend clears attribution',spacing.legendClear);
   await page.screenshot({path:path.join(out,mode+'-'+size.width+'.png'),fullPage:true});
  }
  await page.setViewportSize({width:1920,height:1080});
  const rows=mode==='alerts'?data.alerts:data.plans;
  const second=page.locator('.ops-record').nth(Math.min(1,rows.length-1));
  const code=await second.locator('small').first().textContent();
  await second.click();await page.waitForTimeout(1100);
  check(mode+' selected row has matching highlight',await page.locator('tr.is-selected .ops-record small').first().textContent()===code);
  if(mode==='alerts'){
   const selected='HIGH';await page.getByLabel('筛选风险等级').selectOption(selected);
   check('risk level filter count',await page.locator('.ops-record').count()===data.alerts.filter(a=>a.level===selected).length);
   await page.getByLabel('筛选风险等级').selectOption('');
  }else{
   await page.getByLabel('筛选粮食品种').selectOption('小麦');
   check('dispatch grain filter count',await page.locator('.ops-record').count()===data.plans.filter(p=>p.grainType==='小麦').length);
   await page.getByLabel('筛选粮食品种').selectOption('');
  }
  const testStatus=mode==='alerts'?'CLOSED':'DRAFT';
  await page.getByLabel('筛选状态',{exact:true}).selectOption(testStatus);
  check(mode+' status filter count',await page.locator('.ops-record').count()===rows.filter(r=>r.status===testStatus).length);
  await page.getByLabel('筛选状态',{exact:true}).selectOption('');
  const scroll=await page.locator('.sk-table__wrap').evaluate(e=>({scroll:e.scrollHeight,client:e.clientHeight}));
  if(scroll.scroll>scroll.client+5){
   await page.locator('.sk-table__wrap').hover();
   await page.mouse.wheel(0,260);await page.waitForTimeout(400);
   check(mode+' queue scrolls manually',await page.locator('.sk-table__wrap').evaluate(e=>e.scrollTop)>0);
  }
 }
 await page.goto(base+'/screen/overview');await page.waitForSelector('.ts-screen',{timeout:30000});await page.waitForTimeout(1700);
 check('existing Data Center still renders',await page.locator('.ts-screen .maplibregl-canvas').count()===1);
 check('no browser JavaScript errors',errors.length===0);
 await context.clearCookies();
 const anonymous=await browser.newContext({viewport:{width:1366,height:768}});
 const anon=await anonymous.newPage();await anon.goto(base+'/screen/alerts');await anon.waitForTimeout(1800);
 // Router may require login, otherwise screen explicitly requests login and keeps data empty.
 check('anonymous sees login or empty authenticated screen',anon.url().includes('/login')||(await anon.locator('.ops-error').textContent()||'').includes('请登录'));
 const result={base,time:new Date().toISOString(),checks:results.length,results,errors,counts:Object.fromEntries(Object.entries(data).map(([k,v])=>[k,v.length]))};
 fs.writeFileSync(path.join(out,'acceptance.json'),JSON.stringify(result,null,2));
 console.log(JSON.stringify({checks:results.length,passed:results.every(r=>r.pass),errors,counts:result.counts}));
 await browser.close();
})().catch(e=>{fs.writeFileSync(path.join(out,'failure.txt'),e.stack);console.error(e);process.exit(1)});
