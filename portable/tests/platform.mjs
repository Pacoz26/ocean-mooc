import assert from 'node:assert/strict'
import {randomUUID} from 'node:crypto'
import {setTimeout as sleep} from 'node:timers/promises'
import {call,login,site} from '../launcher/seed.mjs'

// 由 launcher/start.mjs --test 在独立数据库中执行。按场景串行，首次失败立即退出。
export async function run(){
  let count=0
  function pass(name){ console.log('PASS',String(++count).padStart(2,'0'),name) }
  const t=await login('teacher'),s=await login('student'),a=await login('admin')
  for(const [client,role] of [[t,'TEACHER'],[a,'ADMIN'],[s,'STUDENT']]){
    assert.ok((await call('auth/me',client.token)).roles.includes(role))
  }
  pass('三种身份均由后端确认')
  await assert.rejects(call('auth/login',null,{username:'student',password:'wrong'}),{status:401})
  pass('错误密码被拒绝')
  await assert.rejects(call('v1/admin/audit-logs',s.token),{status:403})
  pass('学生不能读取管理员日志')
  const courses=(await t('courses')).items
  assert.equal(courses.filter(c=>c.status==='DRAFT').length,1)
  assert.equal(courses.filter(c=>c.status==='PENDING_REVIEW').length,1)
  assert.equal(courses.filter(c=>c.status==='PUBLISHED').length,6)
  pass('教师草稿、待审核和已发布课程分布')
  const list=(await s('courses')).items
  assert.deepEqual(list.map(c=>c.id).sort(),courses.filter(c=>c.status==='PUBLISHED').map(c=>c.id).sort())
  pass('课程中心只显示已发布课程')
  const result=(await s('courses?keyword='+encodeURIComponent('软件工程'))).items
  assert.equal(result.length,1)
  const courseId=result[0].id, path='courses/'+courseId
  const course=await s(path), {chapters}=course
  assert.equal(course.courseName,'软件工程导论')
  assert.equal(course.enrolled,true)
  pass('按关键词检索和已选课程识别')
  const urls=new Set()
  for(const item of list){
    const detail=await t('courses/'+item.id)
    assert.ok((await fetch(detail.coverUrl)).ok)
    for(const ch of detail.chapters){
      for(const v of ch.videos){
        const res=await fetch(v.url,{headers:{Range:'bytes=0-3'}})
        assert.equal(res.status,206)
        assert.equal(Buffer.from(await res.arrayBuffer()).toString('hex'),'1a45dfa3')
        urls.add(v.url)
      }
      assert.ok((await (await fetch(ch.attachments[0].url)).text()).includes(ch.title))
    }
  }
  assert.equal(urls.size,8)
  pass('8 个独立 WebM 地址、分段读取、课程封面与对应讲义')
  assert.equal((await fetch(site+'/media/0.webm',{headers:{Range:'bytes=99999999-'}})).status,416)
  assert.equal((await fetch(site+'/media/lessons.json')).status,404)
  pass('无效分段被拒绝，教学素材源文件未公开')
  const other='courses/'+list.find(c=>!c.enrolled).id
  const otherVideo=(await t(other)).chapters[0].videos[0].id
  await assert.rejects(s('videos/'+otherVideo),e=>[403,404].includes(e.status))
  pass('未选课时不能通过学生接口获取视频信息')
  const first=await s(other+'/enrollment',{}), second=await s(other+'/enrollment',{})
  assert.equal(first.id,second.id)
  assert.equal((await s('videos/'+otherVideo)).id,otherVideo)
  assert.equal((await s('enrollments')).totalElements,2)
  pass('加入课程生效，重复选课只记录一次')
  const videoId=chapters[0].videos[0].id
  const sample=(await s('notes?courseId='+courseId)).items[0]
  const target=await s('notes/'+sample.id+'/playback-target')
  assert.ok(target.available)
  assert.equal(target.timestampSeconds,12)
  assert.equal(target.videoId,videoId)
  assert.equal(target.media.url,site+'/media/0.webm')
  pass('示例笔记准确关联第 12 秒及原视频')
  const note={requestId:randomUUID(),courseId,videoId:chapters[1].videos[0].id,timestampSeconds:17,text:'分层设计的职责划分'}
  const saved=await s('notes',note)
  assert.equal((await s('notes',note)).id,saved.id)
  assert.equal((await s('notes/by-request/'+note.requestId)).id,saved.id)
  pass('新增笔记、断线重试去重与请求号查询')
  const ref='notes/'+saved.id
  const update={text:'复习模块分层',timestampSeconds:18,version:saved.version}
  await s(ref,update,'PUT')
  const after=await s(ref+'/playback-target')
  assert.equal(after.timestampSeconds,18)
  assert.equal(after.media.url,site+'/media/1.webm')
  pass('第二章笔记修改后仍绑定第二段视频')
  await assert.rejects(s(ref,{...update,text:'过期修改'},'PUT'),{status:409})
  pass('旧版本修改被拒绝，避免覆盖新内容')
  assert.equal((await s('notes?courseId='+courseId+'&keyword='+encodeURIComponent('复习模块'))).totalElements,1)
  await s(ref,undefined,'DELETE')
  await assert.rejects(s(ref),{status:404})
  pass('按笔记正文搜索并删除')
  const {sessionId}=await s('learning-sessions',{courseId,videoId})
  const event={sessionId,sequence:1,fromSeconds:0,toSeconds:1,positionSeconds:1,activeSeconds:1,playbackRate:1}
  await sleep(1250)
  await s('progress-events',event)
  assert.equal((await s('progress-events',event)).replayed,true)
  const progress=await s(path+'/progress')
  assert.equal(progress.coveredSeconds,1)
  assert.equal(progress.activeSeconds,1)
  assert.equal(progress.videos[0].lastPositionSeconds,1)
  pass('真实等待后上报进度，重放不重复计时，断点可读')
  await assert.rejects(s('progress-events',{...event,sequence:2,fromSeconds:1,toSeconds:30,positionSeconds:30,activeSeconds:29}),e=>[400,409,422].includes(e.status))
  pass('超出会话时长的进度被拒绝')
  const quiz='quizzes/'+chapters[0].quizId
  const {questions}=await s(quiz)
  assert.equal(questions.length,2)
  assert.ok(!/correct|explanation/i.test(JSON.stringify(questions)))
  pass('交卷前题目不含答案和解析')
  const answer=key=>({requestId:randomUUID(),answers:[
    {questionId:questions[0].questionId,selectedOptionId:key},
    {questionId:questions[1].questionId,booleanAnswer:true}]})
  const partial=await s(quiz+'/submissions',answer('a'))
  assert.equal(partial.score,2.5)
  assert.ok(partial.answers[0].explanation)
  pass('部分答对按题给分并提供解析')
  const request=answer('b'),full=await s(quiz+'/submissions',request)
  assert.equal(full.score,10)
  assert.equal((await s(quiz+'/submissions',request)).submissionId,full.submissionId)
  assert.equal((await s('submissions')).totalElements,2)
  pass('满分判定、重复交卷去重、保留两次练习')
  const stats=await t(path+'/statistics')
  assert.equal(stats.noteCount,1)
  assert.equal(stats.quizSubmissionCount,2)
  assert.equal(stats.quizSubmitterCount,1)
  assert.equal(stats.averageActiveSeconds,1)
  assert.equal((await s('statistics')).totalActiveSeconds,1)
  pass('学生学习记录和教师学情统计一致')
  const csv=await fetch(site+'/api/v1/teacher/'+path+'/statistics/export',{headers:{Authorization:'Bearer '+t.token}})
  const file=Buffer.from(await csv.arrayBuffer())
  assert.equal(csv.status,200)
  assert.equal(file.subarray(0,3).toString('hex'),'efbbbf')
  assert.ok(!file.toString().includes(sample.text))
  pass('教师导出带 BOM 的 CSV，未包含示例笔记正文')
  assert.ok((await a('audit-logs')).items.some(l=>l.action==='EXPORT_CSV'&&l.targetId===courseId))
  pass('管理员可追溯本次导出')
  const draft=courses.find(c=>c.status==='DRAFT'),d='courses/'+draft.id
  const review=await t(d+'/submit',{version:draft.version})
  await a(d+'/approve',{reviewId:review.review.reviewId,version:review.course.version,comment:'回归测试审核通过'})
  assert.ok((await s('courses')).items.some(c=>c.id===draft.id))
  pass('教师提交草稿，管理员批准，学生端随即可见')
  const credentials={username:'otheruser',email:'test@example.edu',password:'Study@12345'}
  const outsider=await call('auth/register',null,credentials)
  assert.deepEqual(outsider.profile.roles,['STUDENT'])
  pass('普通注册默认仅授予学生身份')
  await assert.rejects(call('auth/register',null,{...credentials,email:'test2@example.edu'}),{status:409})
  pass('拒绝同名注册')
  const user='users/'+outsider.profile.id
  await a(user+'/enabled',{enabled:false,reason:'测试冻结'},'PATCH')
  await assert.rejects(call('auth/me',outsider.accessToken),e=>[401,403].includes(e.status))
  await a(user+'/enabled',{enabled:true,reason:'测试解冻'},'PATCH')
  assert.equal((await call('auth/me',outsider.accessToken)).username,credentials.username)
  pass('冻结后阻止原会话访问，解冻后恢复')
  const reason={reason:'自动化测试角色变更'}
  await a(user+'/roles/TEACHER',reason,'PUT')
  assert.ok((await call('auth/me',outsider.accessToken)).roles.includes('TEACHER'))
  await assert.rejects(call('v1/teacher/'+path,outsider.accessToken),e=>[403,404].includes(e.status))
  await a(user+'/roles/TEACHER',reason,'DELETE')
  assert.deepEqual((await call('auth/me',outsider.accessToken)).roles,['STUDENT'])
  pass('教师授权、课程归属隔离、撤销不影响学生身份')
  const adminId=(await call('auth/me',a.token)).id
  const owner=(await call('auth/me',t.token)).id
  await assert.rejects(a('users/'+adminId+'/enabled',{enabled:false,...reason},'PATCH'),{status:409})
  pass('管理员不能冻结自己')
  await assert.rejects(a('users/'+owner+'/roles/TEACHER',reason,'DELETE'),{status:409})
  pass('有课程的教师不能被直接撤销资格')
  const child=(await a('categories')).items.find(c=>c.parentId!==null)
  await assert.rejects(a('categories',{name:'三级分类',parentId:child.id,enabled:true}),{status:400})
  pass('分类限两级')
  await assert.rejects(a('categories/'+child.parentId,undefined,'DELETE'),{status:409})
  pass('含子项的分类不能删除')
  const asOther=(url,body)=>call('v1/student/'+url,outsider.accessToken,body)
  await asOther(path+'/enrollment',{})
  await assert.rejects(asOther('notes/'+sample.id),{status:404})
  await assert.rejects(asOther('notes/'+sample.id+'/playback-target'),{status:404})
  pass('同课学生不能读取他人笔记和回跳位置')
  await assert.rejects(asOther('submissions/'+full.submissionId),{status:404})
  pass('同课学生不能查阅他人答卷')
  const group=await t(path+'/statistics')
  assert.equal(group.enrolledCount,2)
  assert.equal(group.averageActiveSeconds,0.5)
  assert.equal(group.averageQuizPercent,100)
  pass('零时长学生纳入时长均值，未交卷者不计入最高成绩均值')
  await assert.rejects(s('notes',{...note,requestId:sample.requestId,text:'误用旧请求号'}),{status:409})
  assert.equal((await s('notes/'+sample.id)).text,sample.text)
  pass('同一请求号更改内容时拒绝覆盖笔记')
  await assert.rejects(s('progress-events',{...event,positionSeconds:0}),{status:409})
  pass('已记录的事件序号不能用于另一条进度')
  const pending=courses.find(c=>c.status==='PENDING_REVIEW')
  const route='courses/'+pending.id
  const reviews=await t(route+'/reviews')
  const payload={reviewId:reviews[0].reviewId,version:pending.version}
  await assert.rejects(a(route+'/reject',{...payload,comment:''}),e=>[400,409].includes(e.status))
  await a(route+'/reject',{...payload,comment:'请补充课程资料'})
  assert.equal((await t(route)).status,'REJECTED')
  pass('驳回必须填写审核意见，教师可查看驳回状态')
  console.log('通过场景数',count)
}
