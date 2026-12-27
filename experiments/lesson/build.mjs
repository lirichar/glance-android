import {readFileSync as read, writeFileSync as write} from 'node:fs'
import {join} from 'node:path'
const base='experiments/lesson'
const inline=(file,type)=>'data:'+type+';base64,'+read('assets/'+file).toString('base64')
const course=read('assets/course.txt','utf8').trim().split(/\r?\n/).map((s,i)=>({
  w:s.split(' '), k:inline('ja/k'+i+'.wav','audio/wav'),
  art:i>=10&&i<20?inline('study-0-'+i+'.jpg','image/jpeg'):null
}))
const html=read(join(base,'index.html'),'utf8')
 .replace('/* DATA */',()=> 'const course='+JSON.stringify(course)+', results='+read('out/lesson/summary.json','utf8')+';')
 .replace('/* APP */',()=>read(join(base,'app.js'),'utf8'))
write('out/lesson/Glance.html',html)
