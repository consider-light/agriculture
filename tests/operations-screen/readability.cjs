const path=require('path'),fs=require('fs'),assert=require('assert/strict');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||require.resolve('playwright',{paths:[path.resolve(__dirname,'..'),path.resolve(__dirname,'../../frontend')]}));
const out=path.resolve(__dirname,'../../artifacts/readability-fix-20261201'),base=process.env.OPS_BASE||'http://127.0.0.1:8088';
fs.mkdirSync(out,{recursive:true});
(async()=>{
 const browser=await chromium.launch({headless:true,...(process.env.CHROME_PATH?{executablePath:process.env.CHROME_PATH}:{})});
 const context=await browser.newContext({viewport:{width:1920,height:1080}});
 const r=await context.request.post(base+'/api/auth/login',{data:{username:'admin',password:'admin123'}});
 const auth=(await r.json()).data;assert.ok(auth?.token);
 await context.addInitScript(({token,user})=>{
  localStorage.setItem('grain_token',token);localStorage.setItem('grain_user',JSON.stringify(user));
  const proto=CanvasRenderingContext2D.prototype,fill=proto.fillText,clear=proto.clearRect;
  const ranking=ctx=>ctx.canvas.closest('.ts-panel')?.querySelector('h2')?.textContent==='区域到达运量';
  proto.clearRect=function(...args){if(ranking(this))this.canvas.__qaTexts=[];return clear.apply(this,args)};
  proto.fillText=function(text,x,y,...rest){
   if(ranking(this)){
    const m=this.getTransform(),t=this.measureText(String(text)),ratio=this.canvas.width/this.canvas.clientWidth||1;
    const px=m.a*x+m.c*y+m.e,py=m.b*x+m.d*y+m.f;
    (this.canvas.__qaTexts??=[]).push({text:String(text),left:(px-t.actualBoundingBoxLeft)/ratio,right:(px+t.actualBoundingBoxRight)/ratio,top:(py-t.actualBoundingBoxAscent)/ratio,bottom:(py+t.actualBoundingBoxDescent)/ratio});
   }
   return fill.call(this,text,x,y,...rest);
  };
 },auth);
 const page=await context.newPage(),errors=[],checks=[],evidence=[];
 page.on('pageerror',e=>errors.push(e.message));
 const check=(name,value)=>{checks.push({name,pass:!!value});assert.ok(value,name)};
 await page.goto(base+'/screen/overview');await page.waitForSelector('.ts-left canvas',{timeout:60000});await page.waitForTimeout(2200);
 for(const size of [{width:1920,height:1080},{width:1440,height:900},{width:1366,height:768}]){
  await page.setViewportSize(size);await page.waitForTimeout(1400);
  const labels=await page.locator('.ts-left>.ts-panel:last-child canvas').evaluate(c=>{
   const all=[...new Map((c.__qaTexts||[]).map(t=>[t.text+':'+Math.round(t.left)+':'+Math.round(t.top),t])).values()];
   return {height:c.clientHeight,width:c.clientWidth,all,ticks:all.filter(t=>t.top>c.clientHeight-28&&/^\d+(?:\.\d+)?(?:千|万)?$/.test(t.text)).sort((a,b)=>a.left-b.left)};
  });
  evidence.push({size,ranking:labels});
  check('ranking '+size.width+' actual canvas tick labels captured',labels.ticks.length>=2);
  check('ranking '+size.width+' ticks have at least 5px clearance',labels.ticks.every((t,i)=>!i||labels.ticks[i-1].right+5<=t.left));
  check('ranking '+size.width+' all labels stay within canvas',labels.all.every(t=>t.left>=-1&&t.right<=labels.width+1&&t.top>=-1&&t.bottom<=labels.height+1));
  await page.screenshot({path:path.join(out,'overview-'+size.width+'.png'),fullPage:true});
 }
 await page.goto(base+'/screen/dispatch');await page.waitForSelector('.ops-record',{timeout:30000});
 for(const size of [{width:1920,height:1080},{width:1440,height:900},{width:1366,height:768},{width:1024,height:768},{width:390,height:844}]){
  await page.setViewportSize(size);await page.waitForTimeout(900);
  const rows=await page.locator('.ops-record').count();
  for(let i=0;i<rows;i++){
   await page.locator('.ops-record').nth(i).click();await page.waitForTimeout(180);
   const clipping=await page.locator('.ops-chain').evaluate(el=>{
    const box=el.getBoundingClientRect(),walker=document.createTreeWalker(el,NodeFilter.SHOW_TEXT),bad=[];let n;
    while(n=walker.nextNode()){
     if(!n.textContent.trim())continue;
     const range=document.createRange();range.selectNodeContents(n);const b=range.getBoundingClientRect();
     if(b.top<box.top-1||b.bottom>box.bottom+1||b.left<box.left-1||b.right>box.right+1)bad.push({text:n.textContent,top:b.top-box.top,bottom:b.bottom-box.top,left:b.left-box.left,right:b.right-box.left,boxHeight:box.height,boxWidth:box.width});
    }
    return {bad,scrollHeight:el.scrollHeight,clientHeight:el.clientHeight,scrollWidth:el.scrollWidth,clientWidth:el.clientWidth};
   });
   evidence.push({size,plan:i,chain:clipping});
   check('dispatch '+size.width+' plan '+i+' every text range visible',clipping.bad.length===0);
   check('dispatch '+size.width+' plan '+i+' no internal overflow',clipping.scrollHeight<=clipping.clientHeight+1&&clipping.scrollWidth<=clipping.clientWidth+1);
  }
  await page.locator('.ops-record').first().click();await page.waitForTimeout(300);
  await page.screenshot({path:path.join(out,'dispatch-'+size.width+'.png'),fullPage:true});
  const overflow=await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1);
  check('dispatch '+size.width+' no page horizontal overflow',!overflow);
 }
 check('no JavaScript errors',errors.length===0);
 const result={time:new Date().toISOString(),base,checks,errors,evidence};
 fs.writeFileSync(path.join(out,'acceptance.json'),JSON.stringify(result,null,2));
 console.log(JSON.stringify({checks:checks.length,passed:checks.every(c=>c.pass),errors}));
 await browser.close();
})().catch(e=>{fs.writeFileSync(path.join(out,'failure.txt'),e.stack);console.error(e);process.exit(1)});
