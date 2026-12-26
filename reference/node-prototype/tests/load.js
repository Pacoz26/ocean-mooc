// 小规模课堂负载，实验数据始终写入临时目录。
import {DatabaseSync} from 'node:sqlite'
import {spawn} from 'node:child_process'
import {once} from 'node:events'
import {mkdtempSync,rmSync} from 'node:fs'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
import {fileURLToPath} from 'node:url'
const root=mkdtempSync(join(tmpdir(),'haida-load-'))
const port=20000+Math.floor(Math.random()*20000)
const proc=spawn(process.execPath,[fileURLToPath(new URL('../server/main.js',import.meta.url))],
 {env:{...process.env,HAIDA_DATA:root,PORT:String(port)},stdio:['ignore','pipe','inherit']})
async function request(path,token='',data){
 const r=await fetch('http://127.0.0.1:'+port+'/api/'+path,{method:data?'POST':'GET',
   headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},body:JSON.stringify(data)})
 const body=await r.json()
 if(!body.ok)throw Error(body.message)
 return body.data
}
async function measure(name,job){
 for(let i=0;i<20;i++)await job(i)
 const times=[]
 await Promise.all(Array.from({length:10},async(_,n)=>{
  for(let i=0;i<20;i++){
   const start=performance.now()
   await job(20+n*20+i)
   times.push(performance.now()-start)
  }
 }))
 times.sort((a,b)=>a-b)
 console.log(name,...[50,95,99,100].map(p=>times[Math.ceil(times.length*p/100)-1].toFixed(2)),times.length)
}
try{
 await Promise.race([once(proc.stdout,'data'),once(proc,'exit').then(()=>{throw Error('服务未启动')})])
 const db=new DatabaseSync(join(root,'mooc.db'))
 db.exec("BEGIN; DELETE FROM learning_note;DELETE FROM enrollment; DELETE FROM answer_record; DELETE FROM learning_progress;")
 for(let i=0;i<38;i++){
  const id=db.prepare("INSERT INTO user_account(account,name,hash) SELECT ?,?,hash FROM user_account WHERE id=1").run('load'+i,'模拟学生'+i).lastInsertRowid
  db.prepare("INSERT INTO user_role VALUES(?,'student')").run(id)
 }
 for(let i=0;i<94;i++){
  const id=db.prepare("INSERT INTO course(teacher,title,category,cover,intro,rights,state) VALUES(2,?,1,0,'演示','自制','已发布')").run('模拟课程'+i).lastInsertRowid
  const chapter=db.prepare("INSERT INTO course_chapter(cid,title) VALUES(?,'第一章')").run(id).lastInsertRowid
  db.prepare("INSERT INTO course_resource(chapter,title,url,seconds) VALUES(?,'示例','local:0',60)").run(chapter)
  db.prepare("INSERT INTO exercise(chapter,opens,closes) VALUES(?,'','')").run(chapter)
 }
 const users=db.prepare("SELECT uid FROM user_role WHERE role='student' ORDER BY uid").all()
 const courses=db.prepare("SELECT id FROM course WHERE state='已发布' ORDER BY id").all()
 for(const [i,u] of users.entries())for(let j=0;j<25;j++){
  const id=courses[(i+j)%100].id
  db.prepare("INSERT INTO enrollment VALUES(?,?,datetime('now'))").run(u.uid,id)
  db.prepare(`INSERT INTO learning_note(uid,vid,pos,body,created) SELECT ?,v.id,10,'基线笔记',datetime('now')
    FROM course_resource v JOIN course_chapter ch ON ch.id=v.chapter WHERE ch.cid=? LIMIT 1`).run(u.uid,id)
 }
 db.exec('COMMIT')
 const count=t=>db.prepare('SELECT count(*) n FROM '+t).get().n
 console.log('Node',process.version,process.platform,process.arch,'SQLite',db.prepare('SELECT sqlite_version() v').get().v)
 console.log('学生',users.length,'已发布课程',courses.length,'选课',count('enrollment'),'初始笔记',count('learning_note'))
 db.close()
 const login=async role=>(await request('auth/login','',{account:role,password:'Haida123',role})).token
 const s=await login('student'),t=await login('teacher')
 console.log('10 个并发请求工作单元，共用 1 个学生会话和 1 个教师会话，单项预热 20 次，再计时 200 次')
 console.log('接口 P50(ms) P95(ms) P99(ms) max(ms) 成功次数')
 await measure('课程检索',()=>request('courses?size=9',s))
 await measure('笔记保存',i=>request('notes',s,{cid:1,chapter:1,vid:1,pos:5,requestId:'load'+i,body:'笔记'+i}))
 await measure('笔记列表',()=>request('notes?cid=1',s))
 await measure('教师课程列表',()=>request('teacher/office',t))
}finally{
 const end=once(proc,'exit');proc.kill();await end;rmSync(root,{recursive:true,force:true})
}
