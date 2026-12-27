import {readFileSync,writeFileSync} from 'node:fs'
import assert from 'node:assert/strict'
const lines=readFileSync('out/lesson/daily.csv','utf8').trim().split(/\r?\n/)
const cols=lines.shift().split(',')
const groups={}
for(const line of lines){
 const values=line.split(',')
 const row=Object.fromEntries(cols.map((name,i)=>[name,i?Number(values[i]):values[i]]))
 const group=groups[values[0]+'-'+row.size+'-'+row.error]??={}
 ;(group[row.seed]??=[]).push(row)
 assert(row.questions<=10&&row.mastered*6<=row.solid&&row.solid<=row.covered&&row.covered<=row.size*6)
}
const mid=a=>{a.sort((x,y)=>x-y);return (a[14]+a[15])/2}
const report={}
console.log('plan-size-error first all day30 day60 day90 solid30 pending late unresolved waiting questions core lateError')
for(const [key,runs] of Object.entries(groups)){
 const many=Object.values(runs)
 assert(many.length===30&&many.every(r=>r.length===180))
 const day=(d,k)=>mid(many.map(r=>r[d-1][k]))
 const first=n=>many.map(r=>r.find(x=>x.mastered>=n)?.day??181)
 const calc=f=>+mid(many.map(r=>f(r.slice(0,60)))).toFixed(1)
 const data=report[key]={first:mid(first(1)),all:mid(first(many[0][0].size)),day30:day(30,'mastered'),day60:day(60,'mastered'),day90:day(90,'mastered'),solid30:day(30,'solid'),
  pending:calc(r=>r.reduce((s,x)=>s+x.backlog,0)/60),late:calc(r=>Math.max(...r.map(x=>x.late))),unresolved:calc(r=>r.reduce((s,x)=>s+x.unresolved,0)/60),waiting:calc(r=>Math.max(...r.map(x=>x.waiting))),questions:calc(r=>r.reduce((s,x)=>s+x.questions,0)),core:calc(r=>r.reduce((s,x)=>s+x.core,0)),lateError:calc(r=>Math.max(...r.map(x=>x.lateError)))}
 console.log(key,Object.values(data).join(' '))
 data.series=Array.from({length:180},(_,i)=>[day(i+1,'mastered'),day(i+1,'solid'),day(i+1,'covered'),day(i+1,'unresolved'),day(i+1,'backlog')])
}
assert.deepEqual(Object.values(groups['CURRENT-46-0']).slice(0,5).map(r=>r.find(x=>x.mastered)?.day),[144,144,144,141,140])
writeFileSync('out/lesson/summary.json',JSON.stringify(report))
