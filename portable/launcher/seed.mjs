import {readFileSync} from 'node:fs'
import {randomUUID} from 'node:crypto'
import {setTimeout as sleep} from 'node:timers/promises'
export const site='http://127.0.0.1:4173'
const lessons=JSON.parse(readFileSync(new URL('../media/lessons.json',import.meta.url),'utf8'))

// 安装和回归测试都走用户实际访问的 Web 代理，不直接修改 H2 表。
export async function call(path,token,body,method=body===undefined?'GET':'POST'){
  const response=await fetch(site+'/api/'+path,{method,signal:AbortSignal.timeout(20000),
    headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{})},
    body:JSON.stringify(body)})
  const data=await response.json()
  if(!response.ok||data.code!=='OK')
    throw Object.assign(new Error(`${path} · ${data.code} · ${data.message}`),{status:response.status})
  return data.data
}
export async function login(role){
  const password=role[0].toUpperCase()+role.slice(1)+'@12345'
  const {accessToken}=await call('auth/login',null,{username:role,password})
  const request=(path,body,method)=>call('v1/'+role+'/'+path,accessToken,body,method)
  request.token=accessToken
  return request
}

const judgments=[
  ['给笔记绑定视频之前，应由服务端核对学生与课程的关系。',true,'服务端负责权限和选课约束。'],
  ['结构图中的连线表示数据一定按照时间先后流动。',false,'结构图强调调用层次，不能由此推断全部执行顺序。'],
  ['栈为空时仍可以直接弹出一个有效元素。',false,'先判断栈是否为空，再进行出栈操作。'],
  ['广度优先遍历可以在顶点首次入队时标记它。',true,'入队时标记能够避免多条边导致的重复入队。'],
  ['切线 y = 2x − 1 经过点 (1, 1)。',true,'令 x = 1，可得 y = 1。'],
  ['潮差和潮周期都以米为单位。',false,'潮周期衡量时间间隔。'],
  ['只约束学生编号唯一就可以允许同一学生选多门课程。',false,'学生编号和课程编号应作为一组来判断重复。'],
  ['覆盖范围不变，正方形格网边长减半，格子数量约为原来的四倍。',true,'行列数分别加倍，总数约为四倍。']
]
function makeQuiz(i){
  const row=lessons[i], [stem,correctBoolean,explanation]=judgments[i]
  const choices=i%2?[row[11],row[12]]:[row[12],row[11]]
  return {openAt:null,closeAt:null,questions:[
    {type:'SINGLE',stem:row[10],explanation:row[13],score:7.5,
      options:choices.map((text,j)=>({optionId:'ab'[j],text})),correctOptionIds:[i%2?'a':'b']},
    {type:'TRUE_FALSE',stem,explanation,score:2.5,options:[],correctOptionIds:[],correctBoolean}
  ]}
}

export async function prepare(){
  // Spring 的 health 可能先于示例账号、章节初始化完成。
  let teacher,original
  for(let attempt=0;attempt<20;attempt++){
    try{
      teacher=await login('teacher')
      const list=await teacher('courses')
      if(list.totalElements===1){
        original=await teacher('courses/'+list.items[0].id)
        if(original.chapters?.[1]?.videos.length===1)break
      }
    }catch(e){if(e.status!==401)throw e}
    await sleep(900)
  }
  if(!original?.courseName.includes('B3')||original.status!=='DRAFT'||original.chapters.length!==2)
    throw new Error('初始数据结构与便携包不符，已停止写入')
  const admin=await login('admin')
  const category=async(name,parentId=null)=>(await admin('categories',{name,parentId,enabled:true})).id
  const cs=await category('计算机科学'),math=await category('数学')
  const catalog=[
    ['近岸观测数据实践',original.categoryId,[[5,7],[4]],'draft'],
    ['图的遍历专题',await category('算法专题',cs),[[3]],'review'],
    ['地理信息系统',await category('空间信息',cs),[[7]]],
    ['数据库原理',await category('数据库',cs),[[6]]],
    ['高等数学',await category('微积分',math),[[4]]],
    ['海洋科学导论',original.categoryId,[[5]]],
    ['数据结构',await category('数据结构',cs),[[2],[3]]],
    ['软件工程导论',await category('软件工程',cs),[[0],[1]]]
  ]
  for(const [courseName,categoryId,groups,state] of catalog){
    const draft=state==='draft', first=groups[0][0]
    const payload={courseName,categoryId,coverUrl:site+'/covers/'+first+'.svg',
      description:groups.flat().map(i=>lessons[i][3]).join('。')+'。可结合章节讲义进行练习。'}
    let course=draft?await teacher('courses/'+original.id,{...payload,version:original.version},'PUT'):await teacher('courses',payload)
    const path='courses/'+course.id
    async function write(url,fields,existing){
      course=await teacher(path+url+(existing?'/'+existing.id:''),{...fields,courseVersion:course.version},existing?'PUT':'POST')
    }
    for(const [n,indices] of groups.entries()){
      const previous=draft?original.chapters[n]:null
      const title=draft?['观测与空间表达','变化率基础'][n]:lessons[indices[0]][2]
      await write('/chapters',{title},previous)
      const chapter='/chapters/'+course.chapters[n].id
      for(const [j,i] of indices.entries()){
        await write(chapter+'/videos',{title:lessons[i][2],url:site+'/media/'+i+'.webm',
          durationSeconds:60,resourceStatus:'VALID'},previous?.videos[j])
        await write(chapter+'/attachments',{name:lessons[i][2]+' · 随堂讲义',
          url:site+'/handouts/'+i+'.html',resourceStatus:'VALID'},previous?.attachments[j])
      }
      await teacher(path+chapter+'/quiz',makeQuiz(indices[0]),'PUT')
    }
    const check=await teacher(path+'/completeness')
    if(!check.complete)throw new Error(JSON.stringify(check.errors))
    if(draft)continue
    const review=await teacher(path+'/submit',{version:course.version})
    if(state==='review')continue
    await admin(path+'/approve',{reviewId:review.review.reviewId,version:review.course.version,comment:'演示课程初始化，已配置本地视频、讲义与测验。'})
    console.log('已发布',courseName)
    if(first===0){
      const student=await login('student')
      await student(path+'/enrollment',{})
      await student('notes',{requestId:randomUUID(),courseId:course.id,videoId:course.chapters[0].videos[0].id,
        timestampSeconds:12,text:'示例笔记 · 播放位置和笔记文字分别由谁提供？点击时间点回看。'})
    }
  }
}
