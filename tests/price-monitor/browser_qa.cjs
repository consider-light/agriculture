const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'C:/Users/stc_0/information-system-ui-20261130/frontend/node_modules/playwright');
const fs=require('fs'),path=require('path');
const out=process.env.ERP_QA_OUT||'C:/Users/stc_0/grain-price-integration/evidence';fs.mkdirSync(out,{recursive:true});
const results=[];const check=(name,ok,detail)=>{results.push({name,pass:!!ok,detail});if(!ok)throw Error(name+': '+JSON.stringify(detail));};
(async()=>{
 const browser=await chromium.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true});
 const context=await browser.newContext({viewport:{width:1600,height:1100}});
 const errors=[];const page=await context.newPage();page.on('pageerror',e=>errors.push(e.message));
 const base=process.env.ERP_BASE||'http://127.0.0.1:8088';
 const auth=await context.request.post(base+'/api/auth/login',{data:{username:'admin',password:'admin123'}});const a=(await auth.json()).data;
 await context.addInitScript(({token,user})=>{localStorage.setItem('grain_token',token);localStorage.setItem('grain_user',JSON.stringify(user));},{token:a.token,user:a.user});
 await page.goto(base+'/prices');await page.locator('.price-card').first().waitFor();await page.waitForTimeout(1500);
 check('Four grain cards',await page.locator('.price-card').count()===4);
 check('Sidebar price entry',await page.locator('.side-menu [role="menuitem"]').filter({hasText:'粮价监测'}).count()===1);
 const layout=await page.evaluate(()=>({document:document.documentElement.scrollWidth,window:innerWidth,canvases:document.querySelectorAll('canvas').length}));
 check('Desktop no horizontal overflow',layout.document<=layout.window,layout);check('Trend, map and comparison charts rendered',layout.canvases===3,layout);
 await page.screenshot({path:path.join(out,'prices-desktop.png'),fullPage:true});
 for(const grain of ['稻谷','小麦','玉米','大米']){
  const response=page.waitForResponse(r=>r.url().includes('/api/prices/dashboard')&&r.status()===200);
  await page.locator('.price-card').filter({hasText:grain}).click();const d=(await (await response).json()).data;await page.waitForTimeout(300);
  check(grain+' has real latest quote',!!d.selected,{date:d.selected?.priceDate,provider:d.provider,count:d.markets.length});
  check(grain+' positive price',d.stats.mean>0);
  if(grain==='小麦'){check('Wheat raw grain ten-day',d.selected.frequency==='TEN_DAY'&&d.selected.productName.includes('小麦'));check('Wheat historical periods',d.trend.length>=6);check('National period has no fabricated provinces',d.provinces.length===0);await page.screenshot({path:path.join(out,'prices-wheat.png'),fullPage:true});}
 }
 const dashboard=(await (await context.request.get(base+'/api/prices/dashboard',{headers:{Authorization:'Bearer '+a.token}})).json()).data;
 if(dashboard.provinces.length){
  const prov=dashboard.provinces[0];const selected=await context.request.get(base+'/api/prices/dashboard?province='+prov.code,{headers:{Authorization:'Bearer '+a.token}});const d=(await selected.json()).data;
  check('Province filter keeps only selected markets',d.markets.length>0&&d.markets.every(q=>q.provinceCode===prov.code));
  const canvas=page.locator('.map-panel canvas');const b=await canvas.boundingBox();check('Map has visible area',b.width>300&&b.height>300,b);
  await page.locator('.filters .el-select').nth(2).click();await page.getByRole('option',{name:prov.name,exact:true}).click();
  await page.waitForTimeout(400);check('Province selection changes visible market rows',(await page.locator('.quote-panel .el-table__body-wrapper .el-table__row').count())===d.markets.length);
  await page.locator('.price-card').filter({hasText:'大米'}).click();await page.waitForTimeout(300);
  await canvas.scrollIntoViewIfNeeded();
  const pixel=await canvas.evaluate(c=>{const image=c.getContext('2d').getImageData(0,0,c.width,c.height);for(let y=35;y<c.height*.8;y+=5)for(let x=100;x<c.width-30;x+=5){const i=(y*c.width+x)*4;const [r,g,b,a]=image.data.slice(i,i+4);if(a>200&&r<100&&g>95&&g>r*1.3&&g>b)return{x:x*c.clientWidth/c.width,y:y*c.clientHeight/c.height}}return null});
  check('Map contains real price-colored province',!!pixel,pixel);
  const mapBox=await canvas.boundingBox();const clicked=page.waitForResponse(r=>r.url().includes('/api/prices/dashboard')&&new URL(r.url()).searchParams.get('province')&&r.status()===200);
  await page.mouse.click(mapBox.x+pixel.x,mapBox.y+pixel.y);const mapData=(await(await clicked).json()).data;check('Actual map click filters province',mapData.markets.length>0&&new Set(mapData.markets.map(q=>q.provinceCode)).size===1);
  await page.locator('.price-card').filter({hasText:'大米'}).click();await page.waitForTimeout(300);
 }
 const scroll=await page.locator('.quote-panel .el-scrollbar__wrap').evaluate(el=>{el.scrollTop=9999;return {height:el.scrollHeight,client:el.clientHeight,top:el.scrollTop};});
 check('Quote table scrolls when needed and fits current sample',scroll.height<=scroll.client||scroll.top>0,scroll);
 for(const width of [1366,390]){await page.setViewportSize({width,height:900});await page.evaluate(()=>window.scrollTo(0,0));await page.waitForTimeout(500);const d=await page.evaluate(()=>({doc:document.documentElement.scrollWidth,window:innerWidth}));check('No overflow '+width,d.doc<=d.window,d);await page.screenshot({path:path.join(out,'prices-'+width+'.png'),fullPage:true});}
 await page.setViewportSize({width:1600,height:1000});
 for(const route of ['/warehouse','/screen/overview','/screen/alerts','/screen/dispatch']){await page.goto(base+route);await page.waitForTimeout(1300);check('Existing page renders '+route,(await page.locator('#app').innerText()).length>80);}
 check('No JavaScript errors',errors.length===0,errors);
 const nodeLogin=await context.request.post(base+'/api/auth/login',{data:{username:'node',password:'node123'}});const n=(await nodeLogin.json()).data;
 const denied=await context.request.post(base+'/api/prices/sync',{headers:{Authorization:'Bearer '+n.token}});check('Production node cannot trigger collection',denied.status()===403);
 const publicRead=await (await browser.newContext()).request.get(base+'/api/prices/dashboard');check('Production price data requires login',publicRead.status()===403);
 fs.writeFileSync(path.join(out,'browser-results.json'),JSON.stringify({results,errors},null,2));
 await browser.close();console.log(JSON.stringify(results,null,2));
})().catch(e=>{fs.writeFileSync(path.join(out,'browser-results.json'),JSON.stringify({results,error:e.stack},null,2));console.error(e);process.exit(1)});
