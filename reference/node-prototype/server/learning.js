import {get,all,run,check,found,state,num,str,array,now,once,log} from './core.js'
import {allowed} from './courses.js'
export const round=x=>Math.round(x*100)/100
export function resource(u,vid){
  const v=found(get('SELECT v.*,ch.cid FROM course_resource v JOIN course_chapter ch ON ch.id=v.chapter WHERE v.id=?',num(vid)))
  allowed(u,v.cid)
  return v
}
export function record(u,path,b){
  const v=resource(u,b.vid)
  check(v.cid===b.cid&&v.chapter===b.chapter,'课程、章节和视频不匹配')
  const pos=num(b.pos,v.seconds)
  return once(u.id,path,b,()=>{
    if(path==='/notes'){
      const id=run('INSERT INTO learning_note(uid,vid,pos,body,created) VALUES(?,?,?,?,?)',u.id,v.id,pos,str(b.body,2000),now())
      return {id,version:1}
    }
    const start=num(b.start,v.seconds),stop=num(b.stop,v.seconds,start)
    const spent=num(b.spent,2*(stop-start)+0.001)
    check(stop===start?spent===0:spent>0,'无效观看区间')
    return {id:run('INSERT INTO learning_progress VALUES(NULL,?,?,?,?,?,?,?)',u.id,v.id,pos,start,stop,spent,now())}
  })
}
export function notes(u,cid){
  return all(`SELECT n.*,ch.cid,v.title videoTitle,c.title courseTitle,c.state FROM learning_note n
    JOIN course_resource v ON v.id=n.vid JOIN course_chapter ch ON ch.id=v.chapter JOIN course c ON c.id=ch.cid
    WHERE n.uid=? AND (?=0 OR ch.cid=?) ORDER BY n.id DESC`,u.id,cid,cid)
}
export function note(u,id,method,b){
  const row=found(get('SELECT * FROM learning_note WHERE id=? AND uid=?',id,u.id))
  if(method==='GET')return row
  state(row.version===b.version)
  if(method==='DELETE')run('DELETE FROM learning_note WHERE id=?',id)
  else run('UPDATE learning_note SET body=?,version=version+1 WHERE id=?',str(b.body,2000),id)
  return {id}
}
export function judge(u,eid,path,b){
  const ex=found(get('SELECT e.*,ch.cid FROM exercise e JOIN course_chapter ch ON e.chapter=ch.id WHERE e.id=?',eid))
  allowed(u,ex.cid)
  return once(u.id,path,b,()=>{
    check((!ex.opens||ex.opens<=now())&&(!ex.closes||ex.closes>now()),'练习不在开放时间内',409)
    const qs=all('SELECT * FROM question WHERE eid=? ORDER BY id',eid)
    check(qs.length&&array(b.answers).length===qs.length,'请先完成所有题目')
    let score=0,total=0
    const feedback=qs.map((q,i)=>{
      const a=b.answers[i]
      check(Number.isInteger(a)&&a>=0&&a<JSON.parse(q.options).length,'选项无效')
      const ok=a===q.correct
      if(ok)score+=q.points
      total+=q.points
      return {ok,correct:q.correct,explanation:q.explanation}
    })
    score=round(score);total=round(total)
    const id=run('INSERT INTO answer_record VALUES(NULL,?,?,?,?,?,?)',u.id,eid,JSON.stringify(b.answers),score,total,now())
    return {id,score,total,feedback}
  })
}
// 覆盖时长取同一视频所有有效区间的并集，学习时长允许重复观看。
export function coverage(events){
  let end=0,length=0
  for(const r of [...events].sort((a,b)=>a.start-b.start)){
    length+=Math.max(0,r.stop-Math.max(end,r.start))
    end=Math.max(end,r.stop)
  }
  return length
}
const plus=(rows,field)=>rows.reduce((sum,x)=>sum+x[field],0)
export function metrics(uid,cid,from='',to='9999'){
  const videos=all('SELECT v.id,v.seconds,v.title FROM course_resource v JOIN course_chapter c ON c.id=v.chapter WHERE c.cid=? ORDER BY v.id',cid)
  let recent=0,lastVid=videos[0]?.id, noteCount=0
  for(const v of videos){
    const rows=all('SELECT * FROM learning_progress WHERE uid=? AND vid=? AND created>=? AND created<? ORDER BY id',uid,v.id,from,to)
    v.watched=coverage(rows)
    v.spent=plus(rows,'spent')
    v.pos=rows.at(-1)?.pos||0
    if(rows.at(-1)?.id>recent){recent=rows.at(-1).id;lastVid=v.id}
    noteCount+=get('SELECT count(*) n FROM learning_note WHERE uid=? AND vid=? AND created>=? AND created<?',uid,v.id,from,to).n
  }
  const tests=all(`SELECT a.id,a.eid,a.score,a.total,a.created,ch.title FROM answer_record a JOIN exercise e ON e.id=a.eid
    JOIN course_chapter ch ON ch.id=e.chapter WHERE a.uid=? AND ch.cid=? AND a.created>=? AND a.created<? ORDER BY a.id DESC`,uid,cid,from,to)
  const best={}
  for(const t of tests)if(!best[t.eid]||best[t.eid].score<t.score)best[t.eid]=t
  const top=Object.values(best)
  const rate=top.length?round(100*plus(top,'score')/plus(top,'total')):null
  const duration=plus(videos,'seconds')
  return {videos,lastVid,noteCount,tests,rate,spent:round(plus(videos,'spent')),watched:round(plus(videos,'watched')),
    duration,percent:duration?round(100*plus(videos,'watched')/duration):0}
}
export function personal(u){
  const courses=all(`SELECT c.id,c.title,c.cover,c.state FROM course c JOIN enrollment e ON c.id=e.cid WHERE e.uid=? ORDER BY joined DESC`,u.id)
  for(const c of courses)Object.assign(c,metrics(u.id,c.id))
  const d=new Date()
  const since=start=>round(get('SELECT coalesce(sum(spent),0) t FROM learning_progress WHERE uid=? AND created>=?',u.id,start.toISOString()).t)
  const day=since(new Date(d.toISOString().slice(0,10)))
  const week=since(new Date(Date.now()-7*86400000)),month=since(new Date(Date.now()-30*86400000))
  return {courses,day,week,month}
}
export function analytics(u,id,q){
  const course=allowed(u,id)
  const from=q.from||'',to=q.to||'9999'
  for(const d of [q.from,q.to])if(d)check(/^\d{4}-\d\d-\d\d$/.test(d)&&isFinite(Date.parse(d))&&new Date(d).toISOString().startsWith(d),'日期无效')
  check(from<to,'起始日须早于结束日')
  const rows=all(`SELECT a.id,a.name,a.account,a.className FROM enrollment e JOIN user_account a ON a.id=e.uid
    WHERE e.cid=? AND (?='' OR a.className=?) ORDER BY a.id`,id,q.className||'',q.className||'')
  for(const r of rows)Object.assign(r,metrics(r.id,id,from,to))
  const graded=rows.filter(x=>x.rate!==null),n=rows.length||1
  return {title:course.title,rows,count:rows.length,percent:round(plus(rows,'percent')/n),spent:round(plus(rows,'spent')/n),
    passed:round(rows.filter(x=>x.percent>=90).length*100/n),noteCount:plus(rows,'noteCount'),
    rate:graded.length?round(plus(graded,'rate')/graded.length):null}
}
export function csv(u,id,q){
  const {rows}=analytics(u,id,q)
  log(u.id,'导出学情',id,rows.length+' 人')
  const cell=s=>'"'+String(s).replace(/^\s*[=+@\-\t\r]/,"'$&").replaceAll('"','""')+'"'
  return '\uFEFF'+[['账号','姓名','班级','完成度(%)','学习时长(秒)','笔记数','作答次数','得分率(%)'],
    ...rows.map(r=>[r.account,r.name,r.className,r.percent,r.spent,r.noteCount,r.tests.length,r.rate??'未提交'])]
    .map(row=>row.map(cell).join(',')).join('\r\n')
}
