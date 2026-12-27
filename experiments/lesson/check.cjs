const {spawn}=require('child_process'),fs=require('fs'),path=require('path'),assert=require('assert'),{pathToFileURL}=require('url')
const app=spawn(process.env.CHROME_PATH||'C:/Program Files/Google/Chrome/Application/chrome.exe',['--headless=new','--user-data-dir='+path.resolve('out/lesson/chrome-check'),'--remote-debugging-pipe','--disable-background-networking','--disable-extensions','--no-first-run','--no-default-browser-check','--disable-sync','--mute-audio','--autoplay-policy=no-user-gesture-required','about:blank'],{stdio:['ignore','ignore','ignore','pipe','pipe'],windowsHide:true})
let queue={},id=0,buf='',session,errors=[]
app.stdio[4].setEncoding('utf8')
app.stdio[4].on('data',data=>{buf+=data;let ix;while((ix=buf.indexOf('\0'))>=0){
const msg=JSON.parse(buf.slice(0,ix));buf=buf.slice(ix+1)
if(msg.id)queue[msg.id](msg)
if(msg.method==='Runtime.exceptionThrown')errors.push(msg.params.exceptionDetails.exception.description)
}})
function send(method,params={},sessionId=session){return new Promise((yes,no)=>{id++;queue[id]=msg=>msg.error?no(msg.error):yes(msg.result);app.stdio[3].write(JSON.stringify({method,params,id,sessionId})+'\0')})}
const wait=n=>new Promise(r=>setTimeout(r,n))
async function js(expression){const result=await send('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true}); if(result.exceptionDetails)throw Error(result.exceptionDetails.exception.description);return result.result.value}
async function size(width,height){await send('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:1,mobile:false});await wait(140)}
async function snap(n){await wait(160);fs.writeFileSync('out/lesson/'+n+'.png',Buffer.from((await send('Page.captureScreenshot')).data,'base64'))}
const timer=setTimeout(()=>{console.error('timeout');app.kill();process.exit(1)},45000)
;(async()=>{
let t=await send('Target.createTarget',{url:'about:blank'})
session=(await send('Target.attachToTarget',{targetId:t.targetId,flatten:true})).sessionId
await send('Runtime.enable');await size(1200,890)
await send('Page.navigate',{url:pathToFileURL(path.resolve('out/lesson/Glance.html')).href});await wait(500)
console.log('loaded',errors,await js('document.title'))
await snap('desktop')
await size(360,760)
await snap('home')
await js("document.querySelector('.primary').click()")
await snap('question')
await js("$('key17').click()");await snap('miss')
await js("document.querySelector('.close').click();document.querySelector('.primary').click()")
assert(await js("run.items[0].retry"))
await js("$('key11').click()");await wait(500)
console.log('audio',await js('audio.duration'),await js('run.items.length'))
assert.equal(await js('run.items.length'),11)
for(let n=1;n<=10;n++){
 if(n===3)assert(await js('run.items[run.pos].check'))
 await js(`(()=>{const t=run.items[run.pos];if(t.m===6){$('spelling').value=word(t.i)[2];$('spelling').form.requestSubmit()}else { $('key'+t.i).click();if($('choose'))$('choose').click() }})()`)
 await wait(480)
}
await snap('result');assert(await js('run.done&&run.hits===9&&run.later.has(11)'))
await js("document.querySelector('.row').click()");await snap('wall')
await js("start('new');nextCard();nextCard();mute()")
for(let j=0;j<4;j++){await js('answer(run.items[run.pos].i)');await wait(480)}
assert(await js('run.done&&run.hits===4'))
await js("wall();setHint(2);document.querySelector('[onclick^=detail]').click()")
await js("document.querySelector('.close').click()")
assert(await js("!!document.querySelector('.lock')"))
await js('lessons()');await snap('grid')
await js('home();toggleLab(true);changeSize(15);changeError(10);changeMetric(1)');await snap('lab')
await size(320,640)
console.log('narrow overflow',await js(`[document.body.scrollWidth,document.documentElement.clientWidth]`))
await js("toggleLab(false);sessions={};start('review');answer(-1);retry();answer(-1);forward()")
assert(await js("run.pos===1&&run.hits===0&&run.errors.has(11)"))
await js('changeSize(46);changeError(10)')
assert(await js("$('lab').innerText.includes('未达成')"))
assert.deepEqual(errors,[])
console.log('ok')
})().catch(e=>{console.error(e);process.exitCode=1}).finally(async()=>{clearTimeout(timer);app.stdio[3].write(JSON.stringify({method:'Browser.close',id:++id})+'\0'); queue[id]=()=>{}})
