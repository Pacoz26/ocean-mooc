// 浏览器与桌面端共享同一份 Vue 渲染产物和接口服务。浏览器只暴露业务操作。
import {createApiClient,DesktopApiError} from './api-client.js'
import {createStudentService} from './student-service.js'
import {createAuthService} from './auth-service.js'

const key='ocean.browser.student'
const sessionStore={
  saveToken:value=>sessionStorage.setItem(key,value),
  loadToken:()=>sessionStorage.getItem(key),
  clear:()=>sessionStorage.removeItem(key)
}
const config={sessionStore,apiClient:createApiClient({baseUrl:location.origin})}
const auth=createAuthService(config), student=createStudentService(config)

function wrap(methods){
  return Object.fromEntries(Object.entries(methods).map(([key,method])=>[key,async(...args)=>{
    try{return {ok:true,data:await method(...args)}}
    catch({status,code,message,correlationId}){
      return {ok:false,error:{status:status||0,code:code||'BROWSER_ERROR',message,correlationId}}
    }
  }]))
}
async function check(result){
  const profile=await result
  if(profile&&!profile.roles?.includes('STUDENT')){
    sessionStore.clear()
    throw new DesktopApiError(403,'STUDENT_ONLY','请使用学生账号。教师和管理员请从演示首页进入教学管理。')
  }
  return profile
}
let factor=1
window.oceanApi={
  app:wrap({
    getInfo:()=>({name:'海大 MOOC',version:'1.0',electron:'浏览器模式',chrome:'Web',node:'—',platform:navigator.platform,arch:'—'}),
    zoom:direction=>{
      factor=direction==='reset'?1:Math.min(1.5,Math.max(.7,factor+(direction==='in'?.1:-.1)))
      document.body.style.zoom=factor
      return {factor}
    }
  }),
  auth:wrap({
    login:p=>check(auth.login(p.username,p.password)),
    register:p=>check(auth.register(p.username,p.email,p.password)),
    me:()=>check(auth.me()),restore:()=>check(auth.restore()),logout:auth.logout
  }),
  player:wrap({getConfig:()=>({url:location.origin+'/media/0.webm',title:'输入流与中心变换',sourceLabel:'本地教学视频'})}),
  student:wrap({
    categories:student.categories,courses:student.listCourses,course:student.getCourse,
    enroll:student.enroll,enrollments:student.listMyCourses,video:student.getVideo,
    attachments:student.listAttachments,notes:student.listNotes,note:student.getNote,
    noteByRequest:student.getNoteByRequest,createNote:student.createNote,
    updateNote:({noteId,...fields})=>student.updateNote(noteId,fields),deleteNote:student.deleteNote,
    notePlaybackTarget:student.getNotePlaybackTarget,createLearningSession:student.createSession,
    submitProgressEvent:student.submitProgressEvent,progressEvent:student.getProgressEvent,
    courseProgress:student.getCourseProgress,quiz:student.getQuiz,submitQuiz:student.submitQuiz,
    submissions:student.listSubmissions,submission:student.getSubmission,
    submissionByRequest:student.getSubmissionByRequest,statistics:student.getStatistics
  }),
  system:wrap({openExternal:raw=>{
    const url=new URL(raw)
    if(!['http:','https:'].includes(url.protocol)||url.username||url.password)throw new Error('链接格式不正确')
    window.open(url.href,'_blank','noopener,noreferrer')
    return true
  }})
}
import('./assets/index-DF3rIPcK.js').catch(e=>document.getElementById('app').textContent='加载失败，请刷新重试。'+e.message)
