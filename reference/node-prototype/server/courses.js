import {readFileSync} from 'node:fs'
import {dir,all,get,run,check,state,str,object,array,num,found,now,log,password,transaction} from './core.js'

const lessons=JSON.parse(readFileSync(dir+'media/lessons.json','utf8'))
export const sources=lessons.map((l,i)=>({title:l[2],url:'local:'+i}))
export const categories=()=>all('SELECT * FROM course_category ORDER BY id')
const summary=`SELECT c.*,u.name teacherName,k.name categoryName,
 (SELECT count(*) FROM enrollment WHERE cid=c.id) learners,
 (SELECT count(*) FROM course_chapter WHERE cid=c.id) chaptersCount,
 (SELECT sum(seconds) FROM course_resource r JOIN course_chapter ch ON ch.id=r.chapter WHERE ch.cid=c.id) duration
 FROM course c JOIN user_account u ON c.teacher=u.id JOIN course_category k ON k.id=c.category `
export function catalog(uid,q){
  const items=all(summary+`WHERE c.state='已发布' ORDER BY learners DESC,c.id DESC`).filter(c=>
    (!+q.category||c.category==q.category||get('SELECT parent FROM course_category WHERE id=?',c.category).parent==q.category)
    && (c.title+' '+c.teacherName).toLowerCase().includes((q.keyword||'').toLowerCase()))
  for(const c of items) c.joined=!!get('SELECT 1 FROM enrollment WHERE cid=? AND uid=?',c.id,uid)
  let page=num(+(q.page||1),10000,1),size=num(+(q.size||100),100,1)
  return {items:items.slice((page-1)*size,page*size),total:items.length,page}
}
export function managed(u,id){
  const c=found(get(summary+'WHERE c.id=?',id))
  if(u.role==='teacher')found(c.teacher===u.id)
  if(u.role==='student')found(c.state==='已发布')
  return c
}
export function allowed(u,id){
  const c=managed(u,id)
  if(u.role==='student')check(get('SELECT 1 FROM enrollment WHERE cid=? AND uid=?',id,u.id),'请先加入学习',403)
  return c
}
export function detail(u,id){
  const c=managed(u,id),student=u.role==='student'
  c.joined=!student||!!get('SELECT 1 FROM enrollment WHERE cid=? AND uid=?',id,u.id)
  if(!student)c.reviews=all('SELECT * FROM review_record WHERE cid=? ORDER BY id DESC',id)
  c.chapters=all('SELECT * FROM course_chapter WHERE cid=? ORDER BY id',id)
  for(const ch of c.chapters){
    ch.videos=all('SELECT * FROM course_resource WHERE chapter=? ORDER BY id',ch.id)
    if(!c.joined){
      ch.videos=ch.videos.map(({title,seconds})=>({title,seconds}))
      continue
    }
    const ex=get('SELECT * FROM exercise WHERE chapter=?',ch.id)
    ch.eid=ex.id;ch.opens=ex.opens;ch.closes=ex.closes
    ch.available=(!ch.opens||ch.opens<=now())&&(!ch.closes||ch.closes>now())
    ch.questions=student&&!ch.available?[]:all('SELECT * FROM question WHERE eid=? ORDER BY id',ex.id)
    for(const q of ch.questions){
      q.options=JSON.parse(q.options)
      if(student){delete q.correct;delete q.explanation}
    }
  }
  return c
}
function link(s,video=false){
  s=str(s,1024)
  if(video&&sources.some(x=>x.url===s))return s
  check(/^https:\/\/[^/\s]+/i.test(s)&&URL.canParse(s)&&!new URL(s).username,'请填写完整的 HTTPS 链接')
  return s
}
function date(s){
  if(!s)return ''
  check(typeof s==='string'&&Number.isFinite(Date.parse(s)),'时间格式错误')
  return new Date(s).toISOString()
}
export function save(u,b,id){
  const fields=[str(b.title),str(b.intro??'',2000,true),num(b.category),num(b.cover??0,5),str(b.rights??'',300,true)]
  check(get('SELECT 1 FROM course_category WHERE id=?',b.category),'请先选择分类')
  if(id){
    const old=managed(u,id)
    state(old.state==='草稿'&&old.version===b.version)
    run('UPDATE course SET title=?,intro=?,category=?,cover=?,rights=?,version=version+1 WHERE id=?',...fields,id)
    run('DELETE FROM course_chapter WHERE cid=?',id)
  }else id=run("INSERT INTO course(title,intro,category,cover,rights,teacher,state) VALUES(?,?,?,?,?,?,'草稿')",...fields,u.id)
  for(const ch of array(b.chapters)){
    object(ch)
    const chapter=run('INSERT INTO course_chapter VALUES(NULL,?,?)',id,str(ch.title))
    for(const v of array(ch.videos)){
      object(v)
      const url=link(v.url,true)
      run('INSERT INTO course_resource VALUES(NULL,?,?,?,?,?)',chapter,str(v.title),url,
        url.startsWith('local:')?60:num(v.seconds,43200,1),v.attachment?link(v.attachment):'')
    }
    const opens=date(ch.opens),closes=date(ch.closes)
    check(!opens||!closes||opens<closes,'开放时间须早于截止时间')
    const eid=run('INSERT INTO exercise VALUES(NULL,?,?,?)',chapter,opens,closes)
    for(const q of array(ch.questions)){
      object(q)
      check(['单选','判断'].includes(q.kind),'题型无效')
      const options=q.kind==='判断'?['正确','错误']:array(q.options,6).map(s=>str(s,300,true))
      check(Number.isInteger(q.correct)&&q.correct>=0&&q.correct<options.length,'请选择正确答案')
      run('INSERT INTO question VALUES(NULL,?,?,?,?,?,?,?)',eid,q.kind,str(q.stem,600,true),JSON.stringify(options),
        q.correct,Math.round(num(q.points,100,0.01)*100)/100,str(q.explanation??'',600,true))
    }
  }
  log(u.id,'保存草稿',id,b.title)
  return detail(u,id)
}
export function submit(u,id,version){
  const c=detail(u,id)
  state(c.state==='草稿'&&c.version===version)
  check(c.rights&&c.intro&&c.chapters.length,'请补齐简介、授权说明和章节')
  for(const ch of c.chapters){
    check(ch.videos.length,'每章至少需要一个视频')
    for(const q of ch.questions)check(q.stem&&q.options.length>=2&&q.options.every(Boolean)&&
      new Set(q.options).size===q.options.length&&q.explanation,'请补齐题干、不同选项及解析')
  }
  run("UPDATE course SET state='待审核',version=version+1 WHERE id=?",id)
  const reviewId=run('INSERT INTO review_record(cid,submitted) VALUES(?,?)',id,now())
  log(u.id,'提交审核',id,c.title)
  return {reviewId}
}
export function decide(u,id,b){
  const r=found(get('SELECT * FROM review_record WHERE id=?',id))
  state(!r.decision&&managed(u,r.cid).state==='待审核')
  check(['通过','驳回'].includes(b.decision))
  const comment=str(b.comment??'',500,true),pass=b.decision==='通过'
  check(pass||comment,'驳回必须填写意见')
  run('UPDATE review_record SET reviewer=?,decision=?,comment=?,reviewed=? WHERE id=?',u.id,b.decision,comment,now(),id)
  run('UPDATE course SET state=?,version=version+1 WHERE id=?',pass?'已发布':'已驳回',r.cid)
  log(u.id,b.decision,r.cid,comment)
  return {id:r.cid}
}
export function office(u){
  const items=all(summary+(u.role==='admin'?"ORDER BY c.state='待审核' DESC,c.id DESC":'WHERE c.teacher=? ORDER BY c.id DESC'),...u.role==='admin'?[]:[u.id])
  const d={items,categories:categories(),sources}
  if(u.role==='admin'){
    d.users=all(`SELECT a.id,a.name,a.account,a.frozen,group_concat(r.role) roles
      FROM user_account a JOIN user_role r ON a.id=r.uid GROUP BY a.id`)
    d.logs=all('SELECT l.*,a.name FROM operation_log l JOIN user_account a ON l.uid=a.id ORDER BY l.id DESC LIMIT 300')
    d.noteCount=get('SELECT count(*) n FROM learning_note').n
  }
  return d
}
export function changeUser(u,id,action){
  const a=found(get('SELECT * FROM user_account WHERE id=?',id))
  check(id!==u.id&&!get("SELECT 1 FROM user_role WHERE uid=? AND role='admin'",id),'管理员账号受保护',403)
  if(action==='授权教师')run("INSERT OR IGNORE INTO user_role VALUES(?,'teacher')",id)
  else if(action==='撤销教师'){
    check(!get('SELECT 1 FROM course WHERE teacher=?',id),'该教师已有课程，不能撤销',409)
    run("DELETE FROM user_role WHERE uid=? AND role='teacher'",id)
    run("DELETE FROM session WHERE uid=? AND role='teacher'",id)
  }else{
    check(['冻结','解冻'].includes(action))
    run('UPDATE user_account SET frozen=? WHERE id=?',Number(action==='冻结'),id)
  }
  log(u.id,action,id,a.name)
  return {id}
}
export function seed(){
  if(get('SELECT 1 FROM user_account'))return
  transaction(()=>{
    for(const [account,name,r,cls] of [['student','林小满','student','空间一班'],['teacher','陈知远','teacher',''],
      ['admin','管理员','admin',''],['student2','方舟','student','空间二班'],['teacher2','沈澜','teacher','']]){
      const id=run('INSERT INTO user_account(account,name,email,className,hash) VALUES(?,?,?,?,?)',
        account,name,account+'@example.org',cls,password('Haida123'))
      run('INSERT INTO user_role VALUES(?,?)',id,r)
    }
    for(const name of ['计算机科学','数学基础','海洋科学','地理信息'])run('INSERT INTO course_category(name) VALUES(?)',name)
    for(const [i,ids] of [[0,1],[2,3],[4],[5],[6],[7],[1,0],[3]].entries()){
      const l=lessons[ids[0]],teacher={id:[2,3,5].includes(i)?5:2,role:'teacher'}
      const c=save(teacher,{
        title:[...lessons.filter((_,j)=>![1,3].includes(j)).map(a=>a[0]),'软件设计案例研讨','图的遍历专题'][i],
        intro:['用时间戳笔记的案例，学习数据流分析与模块划分。','通过撤销操作和图搜索，理解栈与队列的差别。','从割线到切线，推导一个具体函数的导数。','从观测记录中提取潮差和周期。','从选课业务出发，设计联合唯一约束。','用点、线、面与栅格描述海岸。','围绕笔记回跳，分析模块职责和调用关系。','逐步跟踪队列中每个顶点的变化。'][i],
        category:[1,1,2,3,1,4,1,1][i],cover:i%6,rights:'项目自制文字微课，仅供课程演示。',
        chapters:ids.map(j=>{
          const a=lessons[j]
          return {title:a[1],videos:[{title:a[2],url:'local:'+j}],questions:[
            {kind:'单选',stem:a[10],options:[a[12],a[11]],correct:1,points:7.5,explanation:a[13]},
            {kind:'判断',stem:a[8],correct:0,points:2.5,explanation:a[9]}]}
        })
      })
      if(i===7)continue
      const r=submit(teacher,c.id,c.version)
      if(i===6)continue
      decide({id:3},r.reviewId,{decision:'通过',comment:'自制微课与练习已核对'})
      if(i<2)run('INSERT INTO enrollment VALUES(?,?,?)',4,c.id,now())
      if(i===0){
        run('INSERT INTO enrollment VALUES(?,?,?)',1,1,now())
        run('INSERT INTO learning_progress VALUES(NULL,1,1,24,0,24,24,?)',now())
        run('INSERT INTO learning_note(uid,vid,pos,body,created) VALUES(1,1,12,?,?)','播放器提供位置，学生提供文本。两项输入来自哪里？',now())
        run("INSERT INTO answer_record VALUES(NULL,4,1,'[1,1]',7.5,10,?)",now())
      }
    }
  })
}
