import {Icon,Cover,Sea} from './art.js'
const {createApp,ref,reactive,computed,nextTick}=Vue
const names={student:'学生',teacher:'教师',admin:'管理员'}
const menus={
  student:{'课程中心':'grid','我的学习':'play','我的笔记':'note','学习记录':'chart'},
  teacher:{'课程管理':'book','学情统计':'chart'},
  admin:{'课程审核':'tick','课程管理':'book','账号权限':'user','课程分类':'grid','操作日志':'list'}
}
const clock=s=>Math.floor((s||0)/60).toString().padStart(2,'0')+':'+Math.floor((s||0)%60).toString().padStart(2,'0')
const stamp=s=>s?new Date(s).toLocaleString('zh-CN',{hour12:false}):'—'
const percent=n=>n==null?'未提交':n+'%'
const rid=()=>crypto.randomUUID()
const app=createApp({setup(){
  const user=ref(null),form=reactive({account:'student',password:'Haida123',role:'student',email:'',name:'',className:''})
  const token=ref(sessionStorage.hd||''),register=ref(false),busy=ref(false),msg=ref(''),bad=ref(false)
  let timer
  function toast(s,error=false){
    clearTimeout(timer);msg.value=s;bad.value=error
    timer=setTimeout(()=>msg.value='',3600)
  }
  function reset(){filter.className=filter.from=filter.to="";report.value=null;target.value=0;model.value=null;preview.value=null;editText.value="";saved.value=null;decision.value="";sessionStorage.removeItem('hd');token.value='';user.value=null;page.value='';notes.value=[];office.value={items:[]};course.value=null;mine.value={courses:[]};draft.value='';pin.value=null;term.value='';category.value=0}
  async function api(path,method='GET',data){
    let response
    try{
      response=await fetch('/api'+path,{method,headers:{Authorization:'Bearer '+token.value,'Content-Type':'application/json'},
        body:JSON.stringify(data),keepalive:path==='/progress',signal:AbortSignal.timeout(12000)})
    }catch{throw new Error('连接中断，请检查服务后重试')}
    if(response.ok&&path.includes('format=csv'))return response.blob()
    const result=await response.json()
    if(!response.ok){
      if(response.status===401&&user.value)reset()
      throw Object.assign(new Error(result.message),{status:response.status})
    }
    return result.data
  }
  async function act(job){
    if(busy.value)return
    busy.value=true
    try{await job()}catch(e){toast(e.message,true)}finally{busy.value=false}
  }
  function pick(r){Object.assign(form,{role:r,account:r,password:'Haida123'});register.value=false}
  function login(){return act(async()=>{
    if(register.value){await api('/auth/register','POST',form);register.value=false;form.role='student';toast('注册成功，请登录');return}
    const a=await api('/auth/login','POST',{account:form.account,password:form.password,role:form.role})
    sessionStorage.hd=token.value=a.token;form.password=''
    await init()
  })}
  async function init(){
    user.value=await api('/me')
    if(user.value.role==='student')await retry()
    await go(Object.keys(menus[user.value.role])[0])
  }
  async function logout(){
    if(!leave())return
    await stop()
    try{await api('/auth/logout','POST',{})}finally{reset();pick('student')}
  }
  const page=ref(''),items=ref([]),cats=ref([]),category=ref(0),term=ref(''),total=ref(0),pg=ref(1)
  const mine=ref({courses:[]}),notes=ref([]),course=ref(null),office=ref({items:[]}),noteSearch=ref('')
  const active= computed(()=>mine.value.courses.find(x=>x.id===course.value?.id))
  const visibleNotes=computed(()=>notes.value.filter(n=>(n.body+n.courseTitle+n.videoTitle).includes(noteSearch.value)))
  const desktop=location.search.includes("desktop=student")
  const student=computed(()=>user.value?.role==='student')
  const admin=computed(()=>user.value?.role==='admin')
  const teacher=computed(()=>user.value?.role==='teacher')
  async function search(p=1){
    const d=await api('/courses?'+new URLSearchParams({category:category.value||'',keyword:term.value,page:p,size:9}))
    items.value=d.items;cats.value=d.categories;total.value=d.total;pg.value=p
  }
  async function refresh(){mine.value=await api('/personal')}
  async function loadOffice(){
    office.value=await api('/'+user.value.role+'/office')
    cats.value=office.value.categories
  }
  function leave(){
    if(page.value==='课程编辑'&&editable.value&&!confirm('离开编辑页？未保存的更改会丢失。'))return false
    if(draft.value&&!confirm('放弃尚未保存的笔记？'))return false
    draft.value='';pin.value=null
    return true
  }
  async function go(p){
    if(!leave())return
    await stop()
    term.value='';category.value=0;noteSearch.value=''
    if(student.value){
      await refresh()
      if(p==='课程中心')await search()
      if(p==='我的笔记')notes.value=await api('/notes')
    }else{
      await loadOffice()
      if(p==='课程审核')await review(pending.value[0]?.id)
      if(p==='学情统计'){await stats(office.value.items.filter(x=>x.state==='已发布').sort((a,b)=>b.learners-a.learners)[0]?.id);return}
    }
    page.value=p;window.scrollTo(0,0)
  }
  const detailBox=ref(),preview=ref(null)
  async function detail(id){preview.value=await api('/courses/'+id);detailBox.value.showModal()}
  async function enroll(){
    const id=preview.value.id
    await api('/enrollments','POST',{cid:id});detailBox.value.close()
    await study(id)
  }

  // 每个同步事件先进入本账号的本地队列，收到确认后才移除。
  const sync=ref('已同步'),queueCount=ref(0)
  const prefix=()=> 'hd:'+user.value.id+':'+user.value.account+':'
  const keys=()=>Object.keys(localStorage).filter(k=>k.startsWith(prefix())).sort()
  let serial=Promise.resolve(),sequence=0
  function send(key){
    const owner=user.value.id
    const task=serial.then(async()=>{
      if(owner!==user.value?.id||!localStorage.getItem(key))return
      const [path,method,payload]=JSON.parse(localStorage.getItem(key))
      try{
        const r=await api(path,method,payload)
        localStorage.removeItem(key)
        return r
      }catch(e){
        if(e.status&&e.status<500&&e.status!==401&&e.status!==403)localStorage.removeItem(key)
        throw e
      }finally{
        if(user.value){queueCount.value=keys().length;sync.value=queueCount.value?'有记录待重试':'已同步'}
      }
    })
    serial=task.catch(()=>{})
    return task
  }
  function enqueue(path,method,payload){
    const key=prefix()+Date.now()+':'+String(sequence++).padStart(8,'0')+':'+rid()
    localStorage.setItem(key,JSON.stringify([path,method,{...payload,requestId:rid()}]))
    sync.value='同步中';queueCount.value=keys().length
    return send(key)
  }
  async function retry(){
    queueCount.value=keys().length
    for(const k of keys())try{await send(k)}catch(e){toast(e.message,true);break}
    if(user.value&&page.value==='课程学习'){await refresh();notes.value=await api('/notes?cid='+course.value.id)}
  }
  const video=ref(),clip=ref(null),chapter=ref(null),src=ref(''),position=ref(0),speed=ref(1),failed=ref(false)
  const draft=ref(''),pin=ref(null),editor=ref(),saved=ref(null),result=ref(null),answers=ref([]),editText=ref(''),editBox=ref()
  let last=0,start=0,spent=0,playing=false,ready=false,goal=0,instance=0
  function sample(){
    const v=video.value
    if(!v||!ready||v.seeking)return
    const p=Math.min(v.currentTime,clip.value.seconds)
    if(playing&&p>=last&&p-last<2)spent+=(p-last)/Math.max(0.5,v.playbackRate)
    else if(p!==last){flush();start=p}
    position.value=last=p
    if(spent>=4)flush()
  }
  function ids(){return {vid:clip.value.id,cid:course.value.id,chapter:chapter.value.id}}
  function flush(force=false){
    if(!ready||!student.value||(!force&&!spent))return
    const data={...ids(),pos:last,start:spent?start:last,stop:last,spent}
    start=last;spent=0
    enqueue('/progress','PUT',data).then(()=>{if(student.value&&page.value==='课程学习')return refresh()}).catch(e=>toast(e.message,true))
  }
  function resume(){playing=true}
  function pause(){sample();playing=false;flush(true)}
  async function quiz(){if(!leave())return;await stop();again();page.value="章节练习";window.scrollTo(0,0)}
  function seekStart(){flush();playing=false}
  function seekEnd(){
    const v=video.value
    if(!v||!ready)return
    start=position.value=last=Math.min(v.currentTime,clip.value.seconds);spent=0;playing=!v.paused;flush(true)
  }
  function loaded(){
    ready=true
    video.value.playbackRate=speed.value
    video.value.currentTime=Math.min(goal,video.value.duration)
    last=start=position.value=video.value.currentTime
  }
  async function stop(){
    instance++
    if(video.value&&ready){sample();flush(true);ready=false;video.value.pause()}
    playing=false;spent=0
    if(src.value.startsWith('blob:'))URL.revokeObjectURL(src.value)
    src.value=''
    await serial
  }
  async function study(id,note=null){
    const c=await api('/courses/'+id)
    if(!c.joined)return detail(id)
    await refresh()
    notes.value=await api('/notes?cid='+id)
    course.value=c;page.value='课程学习';noteSearch.value=''
    await play(note?.vid||active.value.lastVid,note?.pos)
  }
  async function play(vid,pos){
    if(draft.value&&!leave())return
    pin.value=null
    const c=course.value
    const ch=c.chapters.find(x=>x.videos.some(v=>v.id===vid))
    if(!ch)throw Error('视频不可用，笔记内容已保留')
    await stop()
    const ticket=instance
    chapter.value=ch;clip.value=ch.videos.find(v=>v.id===vid)
    again();failed.value=false
    goal=pos??active.value?.videos.find(v=>v.id===vid)?.pos??0
    position.value=goal
    if(clip.value.url.startsWith('local:')){
      const r=await fetch('/media/'+vid,{headers:{Authorization:'Bearer '+token.value}})
      if(!r.ok){failed.value=true;return}
      const blob=await r.blob()
      if(ticket===instance)src.value=URL.createObjectURL(blob)
    }else src.value=clip.value.url
    window.scrollTo(0,0)
  }
  async function jump(n){
    const fresh=await api('/notes/'+n.id)
    if(page.value==='我的笔记')await study(n.cid,fresh)
    else{
      await api('/courses/'+n.cid)
      if(n.vid===clip.value.id&&ready&&!failed.value){video.value.pause();video.value.currentTime=fresh.pos}
      else await play(n.vid,fresh.pos)
    }
  }
  function lock(){
    if(!ready||failed.value)return toast('请等待视频加载完成',true)
    pin.value=video.value.currentTime;editor.value.focus()
  }
  async function saveNote(){
    if(!ready||failed.value||!draft.value.trim())throw Error('请在视频加载后填写笔记')
    const body=draft.value,pos=pin.value??video.value.currentTime
    try{await enqueue('/notes','POST',{...ids(),pos,body})}
    catch(e){
      if(!e.status||e.status>=500){draft.value='';pin.value=null;throw Error('笔记已暂存在本机，连接恢复后请重试')}
      throw e
    }
    draft.value='';pin.value=null;toast('笔记已保存 · '+clock(pos))
    notes.value=await api('/notes?cid='+course.value.id)
  }
  function editNote(n){saved.value=n;editText.value=n.body;editBox.value.showModal()}
  async function modify(n,remove=false){
    if(remove&&!confirm('确定删除这条笔记？'))return
    await api('/notes/'+n.id,remove?'DELETE':'PUT',{version:n.version,body:editText.value})
    editBox.value.close()
    notes.value=await api('/notes'+(page.value==='课程学习'?'?cid='+course.value.id:''))
    toast(remove?'笔记已删除':'笔记已更新')
  }
  let attempt
  function again(){answers.value=[];result.value=null;attempt=null}
  async function grade(){
    const eid=chapter.value.eid
    const key=JSON.stringify([eid,answers.value])
    if(attempt?.key!==key)attempt={key,requestId:rid()}
    result.value=await api('/exercises/'+eid+'/submit','POST',{answers:answers.value,requestId:attempt.requestId})
    await refresh()
  }
  window.addEventListener('pagehide',()=>{sample();flush(true)})
  window.addEventListener('online',()=>{if(student.value)retry()})
  window.addEventListener('keydown',e=>{
    if(page.value!=='课程学习'||['INPUT','TEXTAREA','SELECT','BUTTON'].includes(e.target.tagName))return
    if(e.key.toLowerCase()==='n'){e.preventDefault();lock()}
  })

  const model=ref(null),decision=ref(''),catName=ref(''),parent=ref(0)
  const report=ref(null),target=ref(0),filter=reactive({from:'',to:'',className:''})
  const pending=computed(()=>office.value.items.filter(c=>c.state==='待审核'))
  const editable=computed(()=>teacher.value&&model.value?.state==='草稿')
  const blankVideo=()=>({url:'local:0',seconds:60,title:'输入流与中心变换',attachment:''})
  const blankChapter=()=>({title:'',videos:[blankVideo()],questions:[],opens:'',closes:''})
  const blankQuestion=()=>({kind:'单选',stem:'',options:['',''],correct:0,points:5,explanation:''})
  function move(list,i,by){
    const next=i+by
    if(next>=0&&next<list.length)list.splice(next,0,...list.splice(i,1))
  }
  function remove(list,i){if(confirm('从当前草稿中移除？保存后生效。'))list.splice(i,1)}
  function source(v,url){
    v.url=url;v.seconds=60
    v.title=office.value.sources.find(s=>s.url===url)?.title||''
  }
  const local=s=>s?new Date(Date.parse(s)-new Date(s).getTimezoneOffset()*60000).toISOString().slice(0,16):''
  function loadForm(c){
    model.value=c
    for(const ch of c.chapters){ch.opens=local(ch.opens);ch.closes=local(ch.closes)}
    page.value='课程编辑';window.scrollTo(0,0)
  }
  async function edit(id){
    loadForm(id?await api('/courses/'+id):{title:'',intro:'',category:cats.value[0]?.id,cover:0,rights:'',state:'草稿',chapters:[blankChapter()]})
  }
  async function save(submit=false){
    const m=model.value
    if(submit&&!confirm('确认已取得资源使用授权并提交审核？待审核时不能编辑。'))return
    const url='/teacher/courses'
    const body=JSON.parse(JSON.stringify(m))
    for(const ch of body.chapters)for(const k of ['opens','closes'])if(ch[k])ch[k]=new Date(ch[k]).toISOString()
    const c=await api(url+(m.id?'/'+m.id:''),m.id?'PUT':'POST',body)
    loadForm(c)
    if(submit){
      await api(url+'/'+c.id+'/submit','POST',{version:c.version})
      page.value='课程管理';await loadOffice()
    }
    toast(submit?'课程已提交审核':'草稿已保存')
  }
  async function revise(){const m=model.value;loadForm(await api('/teacher/courses/'+m.id+'/revise','POST',{version:m.version}))}
  async function review(id){model.value=id?await api('/courses/'+id):null;decision.value=''}
  async function manage(path,data,method='POST'){
    await api('/admin/'+path,method,data);await loadOffice();toast('操作已完成')
  }
  async function decide(action){
    const m=model.value
    if(!confirm('确认'+action+'《'+m.title+'》？'))return
    await manage('reviews/'+m.reviews[0].id+'/decision',{decision:action,comment:decision.value})
    await review(pending.value[0]?.id)
  }
  async function show(c){
    if(confirm('确定'+(c.state==='已下架'?'恢复发布':'下架')+'《'+c.title+'》？'))await manage('courses/'+c.id+'/visibility',{version:c.version})
  }
  async function change(a,action){
    if(confirm('确认对 '+a.name+' 执行“'+action+'”？'))await manage('users/'+a.id,{action})
  }
  async function addCat(){await manage('categories',{name:catName.value,parent:parent.value});catName.value=''}
  async function delCat(c){if(confirm('确定删除分类 '+c.name+'？')){await manage('categories/'+c.id,{},'DELETE');parent.value=0}}
  async function stats(id,download=false){
    if(!id){page.value='学情统计';report.value=null;return}
    const url='/teacher/courses/'+id+'/analytics?'+new URLSearchParams(filter)
    if(download)report.value=await api(url)
    if(download){
      if(!confirm('确认导出当前筛选条件下的学生学情？'))return
      const blob=await api(url+'&format=csv'),a=document.createElement('a')
      a.href=URL.createObjectURL(blob);a.download=report.value.title+'_学情.csv';a.click()
      setTimeout(()=>URL.revokeObjectURL(a.href),2000)
    }else{
      report.value=await api(url);target.value=id;page.value='学情统计'
    }
  }
  if(token.value)act(async()=>{try{await init()}catch(e){reset();throw e}})
  return {desktop,user,names,menus,form,register,pick,login,logout,page,busy,msg,bad,act,go,student,teacher,admin,
    items,term,category,cats,pg,total,search,clock,stamp,percent,mine,notes,course,detail,detailBox,preview,enroll,study,
    video,clip,chapter,src,position,speed,failed,sync,queueCount,retry,active,play,resume,loaded,pause,seekStart,seekEnd,sample,
    quiz,pin,draft,editor,lock,jump,saveNote,noteSearch,visibleNotes,editNote,editBox,editText,modify,saved,result,answers,grade,again,
    office,model,edit,editable,save,revise,move,remove,blankChapter,blankVideo,blankQuestion,source,report,target,filter,stats,
    decision,review,pending,decide,show,change,catName,parent,addCat,delCat}
}})
app.component('ico',Icon).component('cover',Cover).component('sea',Sea)
app.config.errorHandler=e=>{console.error(e);alert(e.message)}
app.mount('#app')
