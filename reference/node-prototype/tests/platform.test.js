// 用独立临时库运行 HTTP 回归测试。编号对应原软件测试报告的业务场景。
import {test,before,after} from 'node:test'
import assert from 'node:assert/strict'
import {DatabaseSync} from 'node:sqlite'
import {mkdtempSync,rmSync} from 'node:fs'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
import {spawn} from 'node:child_process'
import {once} from 'node:events'
import {fileURLToPath} from 'node:url'
const home=mkdtempSync(join(tmpdir(),'haida-test-'))
const port=20000+Math.floor(Math.random()*20000),url='http://127.0.0.1:'+port
const script=fileURLToPath(new URL('../server/main.js',import.meta.url))
let proc,db,S,T,A,B,C,course,review,nid,aid
async function start(){
  proc=spawn(process.execPath,[script],{env:{...process.env,HAIDA_DATA:home,PORT:String(port)},stdio:['ignore','pipe','inherit']})
  await Promise.race([once(proc.stdout,'data'),once(proc,'exit').then(()=>{throw Error('服务未启动')})])
}
async function stop(){const exit=once(proc,'exit');proc.kill();await exit}
async function send(token,path,b,method=b?'POST':'GET',expected=200){
  const r=await fetch(url+'/api'+path,{method,headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify(b)})
  const obj=await r.json()
  assert.equal(r.status,expected,path+' '+obj.message)
  return obj.data
}
const login=async(account,role='student')=>(await send('','/auth/login',{account,role,password:'Haida123'})).token
const read=(t,path,s=200)=>send(t,path,undefined,'GET',s)
const post=(t,path,b,s=200)=>send(t,path,b,'POST',s)
const sql=(s,...a)=>db.prepare(s).get(...a)
const reg={name:'测试',account:'demo123',email:'a@example.org',password:'m'.repeat(72)}
before(async()=>{
  await start()
  db=new DatabaseSync(join(home,'mooc.db'))
  S=await login('student');T=await login('teacher','teacher');A=await login('admin','admin')
  B=await login('student2');C=await login('teacher2','teacher')
})
after(async()=>{db?.close();if(proc?.exitCode==null&&proc?.signalCode==null)await stop();rmSync(home,{recursive:true,force:true})})

test('01 注册拒绝数字字段',async()=>{await post('','/auth/register',{...reg,account:123,password:456},400)})
test('02 注册接受 72 字节，库内无明文',async()=>{
  await post('','/auth/register',reg)
  assert.notEqual(sql("SELECT hash FROM user_account WHERE account='demo123'").hash,reg.password)
})
test('03 拒绝 80 字节与超限多字节密码',async()=>{
  for(const p of ['m'.repeat(80),'海'.repeat(25)])await post('','/auth/register',{...reg,account:'other',password:p},400)
})
test('04 同名并发仅写入一次',async()=>{
  const rs=await Promise.all(['b','c'].map(x=>fetch(url+'/api/auth/register',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({...reg,account:'same',email:x+'@example.org'})})))
  assert.deepEqual(rs.map(r=>r.status).sort(),[200,409])
})
test('05 错误密码',async()=>{await post('','/auth/login',{account:'student',password:'wrong'},401)})
test('06 畸形 JSON、空正文、错误方法、错误媒体类型',async()=>{
  for(const body of ['{',''])assert.equal((await fetch(url+'/api/auth/login',{method:'POST',body,headers:{'Content-Type':'application/json'}})).status,400)
  await read('','/auth/login',405)
  assert.equal((await fetch(url+'/api/auth/login',{method:'POST',body:'abc'})).status,415)
})
test('07 缺失、篡改与过期会话',async()=>{
  const extra=await login('student@example.org')
  db.exec("UPDATE session SET expires=0 WHERE rowid=(SELECT max(rowid) FROM session)")
  for(const t of ['',S+'x',extra])await read(t,'/me',401)
})
test('08 学生不能访问管理员接口',async()=>{await read(S,'/admin/office',403)})
test('09 冻结与解冻即时生效',async()=>{
  await post(A,'/admin/users/4',{action:'冻结'});await read(B,'/me',403)
  await post(A,'/admin/users/4',{action:'解冻'});await read(B,'/me')
})
test('10 教师授权与撤销不影响学生身份',async()=>{
  await post(A,'/admin/users/4',{action:'授权教师'})
  const temp=await login('student2','teacher')
  await post(A,'/admin/users/4',{action:'撤销教师'})
  await read(temp,'/teacher/office',401);await read(B,'/me')
})
test('11 已建课教师不可撤销',async()=>{await post(A,'/admin/users/2',{action:'撤销教师'},409)})
test('12 管理员不能冻结自己',async()=>{await post(A,'/admin/users/3',{action:'冻结'},403)})
test('13 分类最多两级',async()=>{
  const x=await post(A,'/admin/categories',{name:'二级',parent:1})
  await post(A,'/admin/categories',{name:'三级',parent:x.id},400)
})
test('14 分类引用保护',async()=>{for(const n of [1,2])await send(A,'/admin/categories/'+n,{},'DELETE',409)})
const build='/teacher/courses',courses='/courses/'
const propose=()=>build+'/'+course.id+'/submit'
const decision=()=>'/admin/reviews/'+review.reviewId+'/decision'
test('15 草稿保存两章、三视频、两附件',async()=>{
  const original=await read(T,'/courses/1')
  original.title='课堂验收'
  original.chapters[0].videos.push({...original.chapters[0].videos[0],title:'第二节'})
  for(const ch of original.chapters)ch.videos[0].attachment='https://example.org/notes.pdf'
  original.chapters[0].questions[0].stem=''
  course=await post(T,build,original)
  const videos=course.chapters.flatMap(c=>c.videos)
  assert.equal(videos.length,3);assert.equal(videos.filter(v=>v.attachment).length,2)
  await read(S,courses+course.id,404)
})
test('16 跨教师读写课程被拒',async()=>{
  await read(C,courses+course.id,404);await send(C,build+'/'+course.id,course,'PUT',404)
})
test('17 补全练习再提审',async()=>{
  await post(T,propose(),course,400)
  course.chapters[0].questions[0].stem='如何进行权限检查？'
  course=await send(T,build+'/'+course.id,course,'PUT')
  review=await post(T,propose(),course)
})
test('18 待审只读，学生不可见',async()=>{
  await send(T,build+'/'+course.id,course,'PUT',409);await read(S,courses+course.id,404)
})
test('19 驳回意见必填',async()=>{
  await post(A,decision(),{decision:'驳回',comment:' '},400)
  await post(A,decision(),{decision:'驳回',comment:'补充大纲'})
})
test('20 驳回、修订、重提',async()=>{
  course=await read(T,courses+course.id)
  assert.equal(course.state,'已驳回')
  course=await post(T,build+'/'+course.id+'/revise',course)
  course.intro+=' 已补充。'
  course=await send(T,build+'/'+course.id,course,'PUT')
  review=await post(T,propose(),course)
})
test('21 审批按审核编号定位，其他课程仍待审（接口层）',async()=>{
  const other=await read(A,'/courses/7')
  await post(A,decision(),{decision:'通过'})
  assert.deepEqual(await read(A,'/courses/7'),other)
})
test('22 同一审核并发决定仅一项生效',async()=>{
  const results=await Promise.all(['通过','驳回'].map(decision=>fetch(url+'/api/admin/reviews/7/decision',
    {method:'POST',headers:{Authorization:'Bearer '+A,'Content-Type':'application/json'},body:JSON.stringify({decision,comment:'确认'})})))
  assert.deepEqual(results.map(x=>x.status).sort(),[200,409])
})
test('23 注入审计写入故障，状态和审核记录回滚',async()=>{
  const {reviewId}=await post(T,build+'/8/submit',{version:1})
  db.exec("CREATE TRIGGER fail BEFORE INSERT ON operation_log BEGIN SELECT RAISE(ABORT,'expected test fault'); END")
  try{
    await post(A,'/admin/reviews/'+reviewId+'/decision',{decision:'通过'},500)
    const c=await read(A,'/courses/8')
    assert.equal(c.state,'待审核');assert.equal(c.reviews[0].decision,null)
  }finally{db.exec('DROP TRIGGER fail')}
})
test('24 已发布课程只读',async()=>{await send(T,build+'/1',await read(T,'/courses/1'),'PUT',409)})
test('25 关键词和分类筛选仅返回已发布课程',async()=>{
  const q=await read(S,'/courses?keyword=软件工程&category=1')
  assert.equal(q.total,1);assert.equal(q.items[0].id,1)
  assert.equal((await read(S,'/courses?keyword=图的遍历专题')).total,0)
})
const media=(t,id)=>fetch(url+'/media/'+id,{headers:{Authorization:'Bearer '+t,Range:'bytes=0-99'}})
test('26 未选课只能查看大纲',async()=>{
  const c=await read(S,'/courses/2')
  assert.equal(c.chapters[0].videos[0].url,undefined);assert.equal(c.chapters[0].questions,undefined)
  assert.equal((await media(S,3)).status,403)
})
test('27 并发加入同一门课只产生一条选课记录',async()=>{
  await Promise.all([0,1].map(()=>post(S,'/enrollments',{cid:3})))
  assert.equal(sql('SELECT count(*) n FROM enrollment WHERE uid=1 AND cid=3').n,1)
})
test('28 视频字节范围与用户隔离',async()=>{
  const r=await media(S,5);assert.equal(r.status,206);assert.equal((await r.arrayBuffer()).byteLength,100)
  assert.equal((await media(B,5)).status,403)
})
const link={cid:3,chapter:5,vid:5}
const progress=(b,status=200)=>send(S,'/progress',{...link,...b},'PUT',status)
const math=async()=>(await read(S,'/personal')).courses.find(c=>c.id===3)
const nb={...link,pos:12.2,body:'私人复习内容',requestId:'note01'}
test('29 四次双向定位小数秒存取（接口层）',async()=>{
  for(const pos of [42.5,7.25,53.75,18.5]){
    await progress({pos,start:pos,stop:pos,spent:0,requestId:'seek'+pos})
    assert.equal((await math()).videos[0].pos,pos)
  }
})
test('30 服务重启后恢复笔记、位置和会话',async()=>{
  nid=(await post(S,'/notes',nb)).id
  await stop();await start()
  assert.equal((await math()).videos[0].pos,18.5)
  assert.equal((await read(S,'/notes/'+nid)).pos,12.2)
})
test('31 重试不产生第二条笔记',async()=>assert.equal((await post(S,'/notes',nb)).id,nid))
test('32 同号不同正文冲突',async()=>{await post(S,'/notes',{...nb,body:'修改'},409)})
test('33 跨身份、跨用户读取笔记均被拒',async()=>{await read(B,'/notes/'+nid,404);await read(T,'/notes/'+nid,403)})
test('34 版本号阻止旧编辑覆盖',async()=>{
  await send(S,'/notes/'+nid,{body:'新版',version:1},'PUT')
  await send(S,'/notes/'+nid,{body:'旧版',version:1},'PUT',409)
})
test('35 跨视频定位所需的原视频编号及秒数',async()=>{
  const n=(await read(S,'/notes')).find(n=>n.id===nid)
  assert.deepEqual([n.vid,n.pos],[5,12.2])
})
test('36 模拟响应丢失后同号重发，不串账号（接口层）',async()=>{
  await post(S,'/notes',nb);assert.equal((await read(S,'/notes?cid=3')).length,1)
  assert.equal((await read(B,'/notes?cid=3')).length,0)
})
const replay={requestId:'p2',pos:50,start:20,stop:50,spent:30}
test('37 区间合并，覆盖 50 秒、学习 60 秒、83.33%',async()=>{
  await progress({requestId:'p1',pos:30,start:0,stop:30,spent:30})
  await progress(replay)
  const m=await math()
  assert.deepEqual([m.watched,m.spent,m.percent],[50,60,83.33])
})
test('38 拖到末尾不增加覆盖量',async()=>{
  await progress({requestId:'p3',pos:60,start:60,stop:60,spent:0})
  assert.equal((await math()).watched,50)
})
test('39 重放不累加，异体拒绝',async()=>{
  await progress(replay);await progress({...replay,pos:51},409);assert.equal((await math()).spent,60)
})
test('40 取题隐藏答案和解析',async()=>{
  const q=(await read(S,'/courses/1')).chapters[0].questions[0]
  assert(!('correct'in q)&&!('explanation'in q))
})
const exam='/exercises/1/submit',full={answers:[1,0],requestId:'exam1'}
test('41 两次混合答卷得分 10 与 2.5',async()=>{
  const r=await post(S,exam,full);aid=r.id;assert.equal(r.score,10)
  assert.equal((await post(S,exam,{answers:[0,0],requestId:'exam2'})).score,2.5)
})
test('42 重复交卷返回原结果',async()=>{
  assert.equal((await post(S,exam,full)).id,aid)
  assert.equal(sql('SELECT count(*) n FROM answer_record WHERE uid=1').n,2)
})
test('43 他人答卷及跨教师统计隔离',async()=>{
  await read(B,'/answers/'+aid,404);await read(C,'/answers/'+aid,403);await read(C,build+'/1/analytics',404)
})
const stats=build+'/1/analytics'
test('44 总长 120 秒，区分完成与未完成',async()=>{
  // 独立统计夹具。B 仅有迁入的覆盖记录，计时列为 0。
  db.exec(`DELETE FROM learning_progress WHERE vid IN (1,2);
    INSERT INTO learning_progress VALUES(NULL,1,1,60,0,60,60,'2026-01-01'),(NULL,1,2,60,0,60,60,'2026-01-01'),
    (NULL,4,1,60,0,60,0,'2026-01-01');`)
  assert.deepEqual((await read(T,stats)).rows.map(r=>r.percent),[100,50])
})
test('45 平均完成度 75%、人均 60 秒、达标率 50%',async()=>{
  const r=await read(T,stats);assert.deepEqual([r.percent,r.spent,r.passed],[75,60,50])
})
test('46 成绩按最高分，未交者不进入分母',async()=>{
  db.exec('DELETE FROM answer_record WHERE uid=4;UPDATE answer_record SET score=8 WHERE score=10')
  assert.equal((await read(T,stats)).rate,80)
})
test('47 审计记录仅管理员可读',async()=>{assert((await read(A,'/admin/office')).logs.length);await read(S,'/admin/office',403)})
const download=q=>fetch(url+'/api'+stats+'?format=csv&'+q,{headers:{Authorization:'Bearer '+T}})
test('48 CSV 编码、班级过滤及隐私',async()=>{
  const raw=Buffer.from(await (await download('className=空间一班')).arrayBuffer())
  assert.equal(raw.subarray(0,3).toString('hex'),'efbbbf')
  assert(raw.toString().includes('林小满')&&!raw.toString().includes('方舟'))
})
const range='from=2026-12-25&to=2026-12-26'
test('49 UTC 日期左闭右开，跨午夜不重计',async()=>{
  db.exec('DELETE FROM learning_note WHERE vid=1')
  for(const d of ['24T23:59:59','25T00:00:00','25T12:00:00','26T00:00:00'])
    db.prepare("INSERT INTO learning_note(uid,vid,pos,body,created) VALUES(1,1,1,'私有正文',?)").run('2026-12-'+d+'.000Z')
  const r=await read(T,stats+'?'+range)
  assert.deepEqual([r.noteCount,r.rows[0].noteCount],[2,2])
  assert.equal((await read(T,stats+'?from=2026-12-26&to=2026-12-27')).noteCount,1)
})
test('50 时间筛选导出不含笔记正文',async()=>{
  const text=await (await download(range)).text()
  assert(!text.includes('私有正文'));assert.equal(text.split('\r\n')[1].split(',')[5],'"2"')
})
test('51 下架后禁止新选与资源访问，恢复发布后笔记仍在',async()=>{
  const url='/admin/courses/3/visibility'
  await post(A,url,await read(A,'/courses/3'))
  assert.equal((await media(S,5)).status,404);await post(B,'/enrollments',{cid:3},404)
  await post(A,url,await read(A,'/courses/3'))
  assert.equal((await read(S,'/notes/'+nid)).body,'新版')
})
test('52 拒绝伪造视频归属、越界定位和空笔记',async()=>{
  for(const patch of [{chapter:1},{pos:61},{pos:-1},{body:' '}])await post(S,'/notes',{...nb,requestId:'boundary',...patch},400)
})
