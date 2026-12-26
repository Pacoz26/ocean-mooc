import http from 'node:http'
import {readFileSync,statSync,createReadStream} from 'node:fs'
import {spawn} from 'node:child_process'
import {dir,auth,identify,role,found,check,num,str,object,transaction,run,get,log,state,digest,now} from './core.js'
import * as Courses from './courses.js'
import * as Learn from './learning.js'

Courses.seed()
function route(method,path,q,b,token){
  const is=m=>method===m
  const requireMethod=m=>check(is(m),'请求方法错误',405)
  if(path==='/health')return {service:'HaidaMOOC'}
  if(['/auth/login','/auth/register'].includes(path)){
    requireMethod('POST')
    return auth(path.split('/').pop(),b)
  }
  const u=identify(token)
  if(is('GET')&&path==='/me')return u
  if(is('POST')&&path==='/auth/logout'){run('DELETE FROM session WHERE digest=?',digest(token));return {}}
  if(['/community','/operations'].includes(path))check(false,'后续版本预留接口',501)
  const match=pattern=>path.match(pattern)?.[1]
  let id
  if(is('GET')&&(id=match(/^\/courses\/(\d+)$/)))return Courses.detail(u,+id)
  if(path.startsWith('/teacher/')||path.startsWith('/admin/')){
    role(u,path.split('/')[1])
    if(is('GET')&&path.endsWith('/office'))return Courses.office(u)
    if(is('POST')&&path==='/teacher/courses')return Courses.save(u,b)
    if(is('PUT')&&(id=match(/^\/teacher\/courses\/(\d+)$/)))return Courses.save(u,b,+id)
    if(is('POST')&&(id=match(/^\/teacher\/courses\/(\d+)\/submit$/)))return Courses.submit(u,+id,b.version)
    if(is('POST')&&(id=match(/^\/teacher\/courses\/(\d+)\/revise$/))){
      const c=Courses.managed(u,+id)
      state(c.state==='已驳回'&&c.version===b.version)
      run("UPDATE course SET state='草稿',version=version+1 WHERE id=?",+id)
      log(u.id,'开始修订',id)
      return Courses.detail(u,+id)
    }
    if(is('GET')&&(id=match(/^\/teacher\/courses\/(\d+)\/analytics$/)))return q.format==='csv'?Learn.csv(u,+id,q):Learn.analytics(u,+id,q)
    if(is('POST')&&(id=match(/^\/admin\/reviews\/(\d+)\/decision$/)))return Courses.decide(u,+id,b)
    if(is('POST')&&(id=match(/^\/admin\/users\/(\d+)$/)))return Courses.changeUser(u,+id,b.action)
    if(is('POST')&&(id=match(/^\/admin\/courses\/(\d+)\/visibility$/))){
      const c=Courses.managed(u,+id)
      state(['已发布','已下架'].includes(c.state)&&c.version===b.version)
      const next=c.state==='已发布'?'已下架':'已发布'
      run('UPDATE course SET state=?,version=version+1 WHERE id=?',next,+id)
      log(u.id,next,id,c.title)
      return {state:next}
    }
    if(is('POST')&&path==='/admin/categories'){
      if(b.parent)check(get('SELECT 1 FROM course_category WHERE id=? AND parent IS NULL',num(b.parent)),'仅支持两级分类')
      const key=run('INSERT INTO course_category(name,parent) VALUES(?,?)',str(b.name,32),b.parent||null)
      log(u.id,'新建分类',key,b.name)
      return {id:key}
    }
    if(is('DELETE')&&(id=match(/^\/admin\/categories\/(\d+)$/))){
      found(get('SELECT 1 FROM course_category WHERE id=?',+id))
      run('DELETE FROM course_category WHERE id=?',+id)
      log(u.id,'删除分类',id)
      return {}
    }
  }else{
    role(u,'student')
    if(is('GET')&&path==='/courses')return {...Courses.catalog(u.id,q),categories:Courses.categories()}
    if(is('GET')&&path==='/personal')return Learn.personal(u)
    if(is('POST')&&path==='/enrollments'){
      Courses.managed(u,num(b.cid))
      run('INSERT OR IGNORE INTO enrollment VALUES(?,?,?)',u.id,b.cid,now())
      return get('SELECT * FROM enrollment WHERE uid=? AND cid=?',u.id,b.cid)
    }
    if((is('PUT')&&path==='/progress')||(is('POST')&&path==='/notes'))return Learn.record(u,path,b)
    if(is('GET')&&path==='/notes')return Learn.notes(u,num(+(q.cid||0)))
    if(['GET','PUT','DELETE'].includes(method)&&(id=match(/^\/notes\/(\d+)$/)))return Learn.note(u,+id,method,b)
    if(is('POST')&&(id=match(/^\/exercises\/(\d+)\/submit$/)))return Learn.judge(u,+id,path,b)
    if(is('GET')&&(id=match(/^\/answers\/(\d+)$/)))return found(get('SELECT * FROM answer_record WHERE uid=? AND id=?',u.id,+id))
  }
  check(false,'接口不存在',404)
}
async function body(req){
  if(['GET','HEAD'].includes(req.method))return {}
  check(req.headers['content-type']?.split(';')[0]==='application/json','需要 JSON 请求',415)
  let size=0,chunks=[]
  for await(const chunk of req){
    size+=chunk.length
    check(size<=1048576,'请求内容过大',413)
    chunks.push(chunk)
  }
  try{return object(JSON.parse(Buffer.concat(chunks)))}catch{check(false,'请求格式错误')}
}
function media(req,res,vid,token){
  const v=Learn.resource(identify(token),vid)
  check(/^local:[0-7]$/.test(v.url),'外部资源请使用原链接',404)
  const file=dir+'media/'+v.url.slice(6)+'.webm'
  const size=statSync(file).size,range=req.headers.range?.match(/^bytes=(\d+)-(\d*)$/)
  const start=range?+range[1]:0,end=range?.[2]?Math.min(+range[2],size-1):size-1
  check(start<=end,'无效播放区间',416)
  res.setHeader('Accept-Ranges','bytes')
  if(range)res.setHeader('Content-Range',`bytes ${start}-${end}/${size}`)
  res.writeHead(range?206:200,{'Content-Type':'video/webm','Content-Length':end-start+1})
  const stream=createReadStream(file,{start,end})
  res.on('close',()=>stream.destroy())
  stream.on('error',()=>res.destroy()).pipe(res)
}
const port=Number(process.env.PORT||8765)
const server=http.createServer(async(req,res)=>{
  const json=(status,obj)=>{res.writeHead(status,{'Content-Type':'application/json; charset=utf-8'});res.end(JSON.stringify(obj))}
  res.setHeader('Cache-Control','no-store')
  res.setHeader('Referrer-Policy','no-referrer')
  res.setHeader('X-Content-Type-Options','nosniff')
  res.setHeader('Content-Security-Policy',"default-src 'self'; script-src 'self' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; media-src 'self' blob: https:; frame-ancestors 'none'; base-uri 'none'")
  try{
    const host=req.headers.host
    check(['localhost:'+port,'127.0.0.1:'+port].includes(host),'请使用本机地址',403)
    if(req.headers.origin)check(req.headers.origin==='http://'+host,'来源不符',403)
    const url=new URL(req.url,'http://'+host),q=Object.fromEntries(url.searchParams)
    const path=url.pathname==='/'?'/index.html':url.pathname
    if(/^\/media\/\d+$/.test(path))return media(req,res,+path.slice(7),req.headers.authorization?.replace(/^Bearer /,'')||'')
    if(!path.startsWith('/api/')){
      check(/^\/(index\.html|app\.js|style\.css|vue\.global\.js|art\.js|icons\.js)$/.test(path),'文件不存在',404)
      const file=readFileSync(dir+'web'+path)
      const mime={html:'text/html',js:'text/javascript',css:'text/css'}[path.split('.').pop()]
      res.writeHead(200,{'Content-Type':mime+'; charset=utf-8'});res.end(file);return
    }
    const data=await body(req)
    const out=transaction(()=>route(req.method,path.slice(4),q,data,req.headers.authorization?.replace(/^Bearer /,'')||''))
    if(typeof out==='string'){
      res.writeHead(200,{'Content-Type':'text/csv; charset=utf-8','Content-Disposition':'attachment; filename=learning.csv'})
      res.end(out)
    }else json(200,{ok:true,message:'成功',data:out})
  }catch(e){
    if(e.errcode===2067||e.errcode===1555)return json(409,{ok:false,message:'账号、邮箱或名称已存在'})
    if(e.errcode===787)return json(409,{ok:false,message:'该分类已有课程或子分类'})
    if(!e.status)console.error(e.message)
    json(e.status||500,{ok:false,message:e.status?e.message:'服务异常，本次变更未提交'})
  }
})
server.on('error',e=>{console.error(e.code==='EADDRINUSE'?'端口已占用，请先关闭之前的服务。':e.message);process.exitCode=1})
server.listen(port,'127.0.0.1',()=>{
  const url='http://127.0.0.1:'+port
  console.log('海大 MOOC  '+url+'   保持此窗口开启，按 Ctrl+C 停止服务。')
  if(process.platform==='win32'&&process.argv.includes('--open')){
    spawn('cmd.exe',['/c','start','',url],{stdio:'ignore'}).on('error',()=>console.log(url))
  }
})
