import fs from 'node:fs'
import path from 'node:path'
import os from 'node:os'
import net from 'node:net'
import {spawn} from 'node:child_process'
import {randomBytes} from 'node:crypto'
import {fileURLToPath} from 'node:url'
import {setTimeout as sleep} from 'node:timers/promises'
import {prepare,site} from './seed.mjs'

const root=fileURLToPath(new URL('..',import.meta.url))
const test=process.argv.includes('--test'), win=process.platform==='win32'
const base=test?fs.mkdtempSync(path.join(os.tmpdir(),'ocean-tests-')):root
const data=path.join(base,'data'), logs=path.join(base,'logs')
const ready=path.join(data,'initialized.json'),api='http://127.0.0.1:8080'
const children=new Set()
let stopping=false
async function stop(exitCode){
  if(stopping)return
  stopping=true
  process.exitCode=exitCode
  await Promise.all([...children].map(child=>new Promise(resolve=>{
    child.once('close',resolve)
    child.kill()
    setTimeout(()=>{if(child.exitCode===null)child.kill('SIGKILL')},4000).unref()
  })))
  if(test)fs.rmSync(base,{recursive:true,force:true,maxRetries:4})
  process.exit(exitCode)
}
for(const signal of ['SIGINT','SIGTERM','SIGHUP'])process.on(signal,()=>stop(0))
function start(name,bin,args,env,optional=false){
  const log=fs.openSync(path.join(logs,name+'.log'),'w')
  const child=spawn(bin,args,{cwd:root,windowsHide:true,env:{...process.env,...env},stdio:['ignore',log,log]})
  fs.closeSync(log)
  children.add(child)
  child.on('error',e=>console.error(name,e.message))
  child.on('close',()=>{
    children.delete(child)
    if(!stopping&&!optional){
      console.error(name+' 已退出。请检查 '+path.join(logs,name+'.log'))
      stop(1)
    }
  })
}
function check(port){
  return new Promise((resolve,reject)=>{
    const socket=net.createServer()
    socket.once('error',()=>reject(new Error('端口 '+port+' 被占用，请先关闭占用该端口的程序或上次演示。')))
    socket.listen(port,'127.0.0.1',()=>socket.close(resolve))
  })
}
async function main(){
  await check(8080)
  await check(4173)
  if(data.includes(';'))throw new Error('请使用不含分号的文件夹路径')
  fs.mkdirSync(data,{recursive:true})
  fs.mkdirSync(logs,{recursive:true})
  const fresh=fs.readdirSync(data).length===0
  if(!fresh&&(!fs.existsSync(ready)||!fs.existsSync(path.join(data,'oceanmooc.mv.db'))))
    throw new Error('发现未完成的初始化或已有其他数据。请先保留该目录，重新解压至空文件夹启动。')
  const runtime=path.join(root,'runtime/bin/java.exe')
  console.log('正在启动海大 MOOC，请保留本窗口。'+(test?'本次自测使用临时数据库。':''))
  start('backend',win&&fs.existsSync(runtime)?runtime:'java',['-Xmx512m','-Dfile.encoding=UTF-8','-jar',path.join(root,'backend/ocean-mooc-backend.jar')],{
    SPRING_PROFILES_ACTIVE:'portable',SERVER_ADDRESS:'127.0.0.1',SERVER_PORT:'8080',
    OCEAN_DATA_DIR:data.replaceAll('\\','/'),OCEAN_PORTABLE_SEED:String(fresh),
    JWT_SECRET:randomBytes(48).toString('hex'),CORS_ALLOWED_ORIGINS:site
  })
  start('web',process.execPath,['web/serve-prod.mjs'],{HOST:'127.0.0.1',PORT:'4173',OCEAN_API_TARGET:api,
    OCEAN_WEB_DIST:path.join(root,'web/dist'),HTTPS_CERT:'',HTTPS_KEY:''})
  for(let i=0;;i++){
    if(i>155)throw new Error('等待启动超时，请查看 logs/backend.log')
    try{if((await fetch(site+'/api/health',{signal:AbortSignal.timeout(1200)})).ok)break}catch{}
    await sleep(1000)
  }
  if(fresh){
    console.log('首次启动，正在通过教师和管理员接口配置课程…')
    await sleep(2000)
    await prepare()
    fs.writeFileSync(ready,JSON.stringify({version:1,initializedAt:new Date()}))
  }
  if(test){
    await (await import('../tests/platform.mjs')).run()
    return stop(0)
  }
  console.log('READY   '+site+'/demo.html\n结束演示请回到本窗口按 Ctrl+C。')
  if(win){
    spawn('explorer.exe',[site+'/demo.html'],{windowsHide:true}).on('error',()=>console.log('请手动打开上方地址'))
    const desktop=path.join(root,'desktop/OceanMOOC.exe')
    if(!process.argv.includes('--web')&&fs.existsSync(desktop))start('desktop',desktop,[],{
      OCEAN_API_BASE_URL:api,OCEAN_AUTHORIZED_VIDEO_URL:site+'/media/0.webm',OCEAN_DEV_SERVER_URL:'',
      OCEAN_ALLOW_SELF_SIGNED_DEMO:'false',OCEAN_AUTHORIZED_VIDEO_TITLE:'输入流与中心变换'
    },true)
  }
}
main().catch(e=>{console.error(e);stop(1)})
