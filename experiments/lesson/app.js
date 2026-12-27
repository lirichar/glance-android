const $=id=>document.getElementById(id)
const screenEl=$('screen')
const word=i=>course[i].w
const ic=(name,n=21)=>`<svg aria-hidden="true" width="${n}" height="${n}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round"><path d="${({
 sound:'M3 9h4l5-4v14l-5-4H3z M16 8q4 4 0 8 M19 5q7 7 0 14',
 arrow:'M4 12h16m-6-6 6 6-6 6',next:'m9 6 6 6-6 6',
 home:'M4 5h16v16H4zM8 3v4m8-4v4M4 10h16M9 15l2 2 4-4',
 book:'M2 5q5-2 10 1 5-3 10-1v15q-5-2-10 1-5-3-10-1zM12 6v15',
 wall:'M3 3h18v18H3zM3 17l5-6 5 5 3-3 5 5M14 8a1.5 1.5 0 1 0 3 0 1.5 1.5 0 1 0-3 0',
 me:'M4 21a8 7 0 0 1 16 0M8 7a4 4 0 1 0 8 0 4 4 0 1 0-8 0'
})[name]}"/></svg>`
const navs=['今日','课程','壁纸','我的']
const page=(html,tab=-1)=>{
 screenEl.innerHTML=html;screenEl.scrollTop=0
 $('nav').innerHTML=tab<0?'':navs.map((t,i)=>`<button class="${tab===i?'active':''}" onclick="go(${i})">${ic(['home','book','wall','me'][i])}${t}</button>`).join('')
}
const primary=(text,fn)=>`<button class="primary" onclick="${fn}">${text}${ic('arrow')}</button>`
const row=(text,info,fn)=>`<button class="h row" onclick="${fn}"><span>${text}</span><span class="h sub">${info}${ic('next',16)}</span></button>`
const mast=()=>`<div class="h top"><div class="name serif">一瞥</div><button class="mobile tag" onclick="toggleLab(true)">对比方案</button><span class="mono">C / 试用</span></div>`
const exitBar=(title,fn='home()')=>`<div class="h top"><button class="close" aria-label="返回" onclick="${fn}">×</button><b>${title}</b><span style="width:42px"></span></div>`
const space='<div class="gap"></div>',fill='<div class="fill"></div>'
const speak=i=>`<button class="bare" aria-label="听 ${word(i)[0]} 的发音" onclick="play(${i})">${ic('sound',19)} ${word(i)[2]}</button>`
const audio=new Audio()
function play(i){
 audio.pause(); audio.src=course[i].k
 audio.play().catch(e=>{if(e.name!=='AbortError'&&$('notice'))$('notice').textContent='请点按声音按钮播放，或换成看字题。'})
}
const hero=i=>`<div class="hero"><img alt="" src="${course[i].art}"><span class="mono">NO. ${String(i+1).padStart(2,'0')} / 46</span>${fill}<b lang="ja" class="serif">${word(i)[0]}</b><div class="h">${word(i)[1]}　${speak(i)}</div></div>`
const details=i=>`<div class="head"><h2>${word(i)[3]}　<small>${word(i)[4]}　·　${word(i)[6]}</small></h2><p lang="ja">${word(i)[7]}</p><p>${word(i)[8]}</p></div>`
const switcher=(labels,ids,sel,action)=>`<div class="switch">${labels.map((l,i)=>`<button aria-pressed="${sel===ids[i]}" class="${sel===ids[i]?'sel':''}" onclick="${action}(${ids[i]})">${l}</button>`).join('')}</div>`
let featured=10, wallpaper=10, hintMode=0, run, sessions={}
function go(i){audio.pause();[home,lessons,wall,me][i]()}
function home(){
 audio.pause()
 const rev=sessions.review,fresh=sessions.new
 const both=rev?.done&&fresh?.done
 const task=(k,s)=>s?.done?`查看${k==='review'?'复习':'新课'}结果`:s?(k==='review'?'继续复习':'继续新课'):(k==='review'?'开始复习':'认识新假名')
 const main=rev?.done&&!fresh?.done?'new':'review',other=main==='review'?'new':'review'
 page(mast()+`<div class="h head"><h1>今天</h1><small>${both?'两组已完成':'五十音　·　清音'}</small></div>
 ${primary(task(main,sessions[main])+'　<span class="sm">'+(sessions[main]?.done?'已完成':main==='review'?'8 个假名':'て　と')+'</span>',"start('"+main+"')")}
 ${row(task(other,sessions[other]),sessions[other]?.done?'已完成':other==='new'?'て　と':'8 个假名',"start('"+other+"')")}
 ${space}<div class="h"><h3>今日一词</h3><button class="bare" onclick="featured=10+(featured-9)%10;home()">换一词　↻</button></div>
 ${hero(featured)}${details(featured)}${fill}
 <button class="bare" onclick="wallpaper=featured;wall()">预览这张锁屏 ${ic('next',15)}</button>`,0)
}
function lessons(){
 let grid=''
 for(const ch of 'あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもや ゆ よらりるれろわ   をん'){
  const i=course.findIndex(c=>c.w[0]===ch)
  grid+=i<0?'<span></span>':`<button class="${i>=10&&i<18?'mark':''}" onclick="detail(${i})">${ch}</button>`
 }
 page(mast()+'<h1>五十音</h1><p>黑底是本次复习范围。点按查字、听音。</p>'+space+'<div lang="ja" class="grid">'+grid+'</div>'+space+row('新课','て　と',"start('new')"),1)
}
function detail(i,origin=1){
 const a=word(i)
 page(exitBar('假名手册','go('+origin+')')+space+(course[i].art?hero(i):`<div class="question">${a[0]} ${a[1]}${speak(i)}</div>`)+space+details(i)+`<p>${a[5]}</p>`+fill+primary(origin===2?'返回壁纸':origin===3?'回到我的':'返回音表','go('+origin+')'))
 play(i)
}
function setHint(j){hintMode=j;wall()}
function wall(){
 const [h,k,roman,kanji,reading,rom,cn,sent,zh]=word(wallpaper)
 const meaning=kanji===cn?kanji:kanji+' · '+cn
 const text=[`<b>${h}　${k}　${roman}</b><br>${meaning}　${reading}<br>${sent}<br>${zh}`,`<b>${kanji}</b>　${reading}<br>${sent}`,''][hintMode]
 page(mast()+`<div class="h head"><h2>锁屏预览</h2><small>不更改系统壁纸</small></div>
 <div class="lock"><div class="clock">08:16</div><img alt="${meaning}" src="${course[wallpaper].art}">${text?'<div class="overlay">'+text+'</div>':''}</div>
 <div class="h"><button aria-label="上一张" class="close" onclick="wallpaper=10+(wallpaper-1)%10;wall()">‹</button><button class="bare" onclick="detail(${wallpaper},2)">看答案</button><button class="close" aria-label="下一张" onclick="wallpaper=10+(wallpaper-9)%10;wall()">›</button></div>
 ${switcher(['完整提示','只看日文','纯插画'],[0,1,2],hintMode,'setHint')}${space}
 <p class="sm">上方留给系统时钟。试切换提示，看看少了中文还能不能想起词义。</p>`,2)
}
function me(){
 const hist=Object.values(sessions)
 page(mast()+'<h1>本次试学</h1>'+space+
 ['review','new'].map((k,j)=>row(j?'新课':'复习',sessions[k]?.done?'查看结果':sessions[k]?'继续':'开始',"start('"+k+"')")).join('')+
 space+'<h3>需要再认的字</h3>'+([ ...new Set(hist.flatMap(s=>[...s.errors]))].map(i=>row(word(i)[0]+'　'+word(i)[1],word(i)[3],'detail('+i+',3)')).join('')||'<p>暂无错题</p>')+
 space+'<p>这是独立样课。刷新页面会清空本次试学，不读写手机学习记录。</p>'+fill+'<button class="secondary" onclick="if(confirm(\'重置这次试学？\')){sessions={};wallpaper=featured=10;hintMode=0;home()}">重置试学</button>',3)
}

// Fixed sample for the interaction, independent of the chart. A retry never advances mastery.
const sample={review:[[11,2],[14,5],[10,9],[17,8],[13,2],[12,0],[15,7],[16,9],[14,6],[10,6]],new:[[18,5],[19,5],[18,2],[19,2]]}
const tips={10:'さ 上面一横，き 上面两横。',11:'シ 的两点上下排，长笔向右上挑。',12:'す 中间有个小圈。',13:'せ 的长横穿过两条竖笔。',14:'ソ 的长笔向左下落，ン 则向右上挑。',15:'た 左边像十字，右边像小小的 こ。',16:'ち 和 さ 的下方弧线朝向相反。',17:'ツ 的两点左右排，长笔向左下落。',18:'て 像一条弯下来的手臂。',19:'と 上面一小笔，下面一道弧线。'}
const prompts={0:'选择这个平假名的读音',7:'选择这个片假名的读音',2:'选出对应的片假名',9:'选出对应的平假名',5:'听读音，选平假名',8:'听读音，选片假名',6:'拼出罗马音'}
const shuffle=list=>{for(let j=list.length-1;j>0;j--){let k=Math.floor(Math.random()*(j+1));[list[k],list[j]]=[list[j],list[k]]}return list}
function start(k){
 audio.pause()
 run=sessions[k]??={k,lesson:k==='new'?18:0,items:sample[k].map(([i,m])=>({i,m})),pos:0,hits:0,errors:new Set(),later:new Set(),corrected:0,muted:false}
 if(run.done)return summary()
 if(run.lesson)return teach()
 if(run.items[run.pos].feedback){
   const t=run.items[run.pos]
   if(t.retry||t.check)return forward()
   return retry()
 }
 quiz()
}
function teach(){
 const i=run.lesson
 page(exitBar('认识假名　'+(i-17)+' / 2')+space+hero(i)+details(i)+'<p>'+tips[i]+'</p>'+fill+primary(i===18?'下一个假名':'开始答题','nextCard()'));play(i)
}
function nextCard(){if(run.lesson===18){run.lesson++;teach()}else{run.lesson=0;quiz()}}
function headQuiz(){
 const n=sample[run.k].length, pos=run.items.slice(0,run.pos).filter(t=>!t.check).length
 return exitBar(run.items[run.pos].check?'回想练习':(run.k==='new'?'新课':'复习')+'　'+(pos+1)+' / '+n)+`<div class="bar"><i style="width:${pos/n*100}%"></i></div>`
}
let chosen=-1
const sounding=m=>[0,5,7,8].includes(m)
function quiz(){
 audio.pause()
 const task=run.items[run.pos],{i}=task,w=word(i)
 const m=task.actual??(run.muted&&sounding(task.m)?(run.k==='new'||task.m===8||task.m===7?9:2):task.m)
 task.actual=m
 chosen=-1
 const listen=m===5||m===8,pick=m===0||m===7
 const label=task.retry?'再试一次':task.check?'隔题回想':prompts[m]
 const pool=shuffle(Array.from({length:10},(_,j)=>j+10).filter(j=>i!==j))
 const near={11:17,17:11,10:16,16:10,14:45,12:13,13:12,15:16,18:19,19:18}[i]
 const ids=shuffle([...new Set([i,task.confuse??near,...pool])].slice(0,4))
 if(task.lastSlot===ids.indexOf(i)){const a=task.lastSlot,b=(a+1)%4;[ids[a],ids[b]]=[ids[b],ids[a]]}
 task.lastSlot=ids.indexOf(i)
 const keys=ids.map((j,n)=>`<button class="key serif" id="key${j}" onclick="${pick?'chooseSound':'answer'}(${j})">${pick?ic('sound')+' '+String.fromCharCode(n+65):word(j)[m===8||m===2?1:0]}</button>`).join('')
 page(headQuiz()+space+`<div class="center"><h2 id="prompt">${label}</h2><small>${label!==prompts[m]?prompts[m]:'　'}</small></div>`+
 `<div class="question serif" lang="ja">${listen?'<button aria-label="再听一次" class="play" onclick="play('+i+')">'+ic('sound',36)+'</button><small>点按重听</small>':w[m===9||m===7?1:0]}</div>`+
 (m===6?`<form onsubmit="event.preventDefault();spell()"><input aria-label="输入罗马音" type="text" id="spelling" autocapitalize="off" autocomplete="off" spellcheck="false" maxlength="6" placeholder="输入罗马音" required>${space}${primary('确认','void 0')}</form>`:
 '<div class="keys">'+keys+'</div>'+(pick?space+'<button id="choose" class="primary" disabled onclick="answer(chosen)">确认选择'+ic('arrow')+'</button>':''))+
 '<div id="notice" role="status"></div>'+fill+'<div class="h">'+(sounding(m)?'<button class="bare" onclick="mute()">不方便听音</button>':'<span></span>')+'<button class="bare" onclick="answer(-1)">想不起来</button></div>')
 if(listen)play(i)
 if(m===6)$('spelling').focus()
}
function mute(){
 run.muted=true
 const task=run.items[run.pos]
 delete task.actual
 quiz()
}
function chooseSound(j){
 play(j)
 if(chosen!==-1)$('key'+chosen).classList.remove('chosen')
 chosen=j
 $('key'+j).classList.add('chosen');$('choose').disabled=false
}
function spell(){
 const value=$('spelling').value.toLowerCase().trim()
 if(!value)return
 const i=run.items[run.pos].i,r=word(i)[2]
 answer(value===r||({shi:'si',tsu:'tu',chi:'ti'})[r]===value?i:-1)
}
function answer(j){
 const task=run.items[run.pos], {i,actual:m}=task
 if(task.sending)return
 audio.pause()
 if(i===j){
   task.sending=true
   if(!task.retry&&!task.check)run.hits++
   if(task.retry)run.corrected++
   if(task.check)run.later.add(i)
   $('prompt').textContent='✓　答对了'
   screenEl.querySelectorAll('button,input').forEach(b=>b.disabled=true)
   if($('key'+i))$('key'+i).classList.add('chosen')
   setTimeout(forward,420);return
 }
 wallpaper=i;hintMode=0;run.errors.add(i)
 if(j>=0)task.confuse=j
 const display=x=>`<div><small>${x===i?'正确答案':'刚才选了'}</small><div class="glyph serif" lang="ja">${word(x)[0]} ${word(x)[1]}</div>${speak(x)}</div>`
 const again=!task.retry&&!task.check
 const revisit=run.pos+3<=run.items.length&&run.items.filter(t=>t.check).length<2
 if(!again)run.later.delete(i)
 page(exitBar('再记一次')+space+`<div class="pair">${display(i)}${j>=0?display(j):''}</div>`+space+
 `<h3>${tips[i]}</h3>${j>=0&&tips[j]&&tips[j]!==tips[i]?'<p>'+tips[j]+'</p>':''}`+details(i)+fill+
 '<p>'+(again?(revisit?'重新认一次。纠正后，隔题再试。':'再认一次，留待下次复习。'):'这次先记在错题里，不用一直重来。')+'</p>'+space+
 primary(again?'重新试一次':'继续',again?'retry()':'forward()'))
 task.feedback=true
 if(!run.muted)play(i)
}
function retry(){const t=run.items[run.pos];t.retry=true;t.feedback=false;quiz()}
function forward(){
 const t=run.items[run.pos]
 if(t.retry&&!t.check&&t.sending){
   const at=run.pos+3
   if(at<=run.items.length&&run.items.filter(t=>t.check).length<2)run.items.splice(at,0,{i:t.i,m:t.actual,check:true,confuse:t.confuse,lastSlot:t.lastSlot})
 }
 run.pos++
 if(run.pos===run.items.length){run.done=true;summary()}else quiz()
}
function summary(){
 const n=sample[run.k].length
 const next=run.k==='new'?'review':'new'
 page(exitBar('本组完成')+space+`<h1>一次答对 ${run.hits} / ${n} 题</h1>`+space+
 `<p>重试答对 ${run.corrected} 次　·　隔题想起 ${run.later.size} 个</p>`+
 (run.errors.size?'<div class="rule"></div><h3>下次再练</h3>'+[...run.errors].map(i=>row(word(i)[0]+'　'+word(i)[1],word(i)[2]+' · 预览锁屏','wallpaper='+i+';hintMode=0;wall()')).join(''):'<p>这组没有错题。</p>')+
 space+'<p>重答只算纠正。每个方向都要在不同日期独立通过两次，才算巩固。</p>'+fill+
 (!sessions[next]?.done?primary(next==='new'?'开始新课':'开始复习',"start('"+next+"')"):'')+'<button class="bare" onclick="home()">回到今天</button>')
}
let size=46, error=0, day=30, metric=0
const plans=['CURRENT','BLOCK','MIX'], names=['A　当前版','B　按组练','C　穿插练']
function toggleLab(show){document.body.classList.toggle('lab',show);window.scrollTo(0,0)}
function changeSize(n){size=n;lab()}
function changeError(n){error=n;lab()}
function changeMetric(n){metric=n;lab()}
function draw(){
 const rs=plans.map(p=>results[p+'-'+size+'-'+error])
 const cap=metric===0?size:size*6
 const x=i=>8+454*i/179,y=v=>117-108*v/cap
 const val=i=>rs[i].series[day-1][metric]
 $('today').textContent='第 '+day+' 天'
 $('chart').innerHTML=[9,63,117].map(a=>`<path d="M8 ${a}H462" stroke="#dededa"/>`).join('')+
 rs.map((r,i)=>`<polyline points="${r.series.map((p,j)=>x(j)+','+y(p[metric])).join(' ')}" fill="none" stroke="${['#8a8a87','#585855','#161616'][i]}" stroke-dasharray="${['3 4','10 4','none'][i]}" stroke-width="${i===2?2.8:2}"/>`).join('')+
 `<path d="M${x(day-1)} 5V120" stroke="#777" stroke-dasharray="2 3"/>`+rs.map((r,i)=>`<circle cx="${x(day-1)}" cy="${y(val(i))}" r="4" fill="${['#999','#555','#111'][i]}" stroke="white"/>`).join('')
 $('counts').innerHTML=rs.map((r,i)=>`<span>${['··· A','– – B','━━ C'][i]}　<b>${val(i)}</b> / ${cap}</span>`).join('')
}
function lab(){
 const rs=plans.map(p=>results[p+'-'+size+'-'+error])
 const fmt=d=>d>180?'未达成':d+' 天'
 $('lab').innerHTML=`<button class="mobile bare" onclick="toggleLab(false)">←　回到试学</button><div class="kicker">一瞥　 /　排课实验　01</div>
 <h1>十道题，怎么安排？</h1>
 <p>每天最多复习十题。比较三种排法，再试做 C 的一组样题。</p>
 <div class="controls">${switcher(['5 个','15 个','46 个'],[5,15,46],size,'changeSize')}${switcher(['全部答对','10% 错误率'],[0,10],error,'changeError')}</div>
 <table><thead><tr><th>复习方案</th><th>首个掌握</th><th>全部掌握</th><th>日均积压¹</th></tr></thead><tbody>
 ${rs.map((r,i)=>`<tr class="${i===2?'best':''}"><td>${names[i]}</td><td>${fmt(r.first)}</td><td>${fmt(r.all)}</td><td>${r.pending} 项</td></tr>`).join('')}</tbody></table>
 <div id="plot">
 <div class="h"><span id="today" class="sm"></span>${switcher(['掌握假名','巩固方向'],[0,1],metric,'changeMetric')}</div>
 <svg id="chart" aria-label="180 天模拟进度" viewBox="0 0 470 122"></svg>
 <input type="range" aria-label="模拟天数" min="1" max="180" value="${day}" oninput="day=Number(this.value);draw()">
 <div id="counts" class="h sm"></div></div>
 ${space}<p class="sm">¹ 前 60 天，每天结束时已到期但没复习的方向数。每种条件模拟 30 次，取中位数。结果只反映排课规则，不预测人的记忆力。</p>
 <details><summary>三种排法与模拟条件</summary>
 <p>A　每次最多五个假名，各考一个方向和一道拼写。<br>B　偶数日先巩固靠前的组。每三天有一天保留拼写，其他天尽量考两个方向。<br>C　四个位置巩固靠前的假名，三个照顾错题与到期项，一个留给最久没练的字。等待满十天的待练项优先。再加至多两道拼写。</p>
 <p>每组按相同规则引入新课，每天最多五个新假名。跟练全对，错误率只作用于复习。纠错不计入基础题量。每个假名六个方向均需独立、到期答对两次。表中天数指首次达到目标，之后仍可能因答错而回落。未达成表示 180 天内至少一半的模拟未达到目标。</p>
 <p>试学为固定样课，不跟随图表变化。错后可重试一次，每组最多额外插入两题回想。例图与语音来自一瞥现有素材，假名录音为 Linkup Nippon 的 Kaori 老师录制。</p></details>`
 draw()
}
home()
lab()
