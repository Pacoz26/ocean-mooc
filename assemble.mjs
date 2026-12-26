import fs from 'node:fs'
import path from 'node:path'
import {fileURLToPath} from 'node:url'
const root=fileURLToPath(new URL('.',import.meta.url))
const from=(...p)=>path.join(root,...p)
const out=from('out','OceanMOOC_desktop')
if(fs.existsSync(out)) throw Error('输出目录已存在。请先改名保留旧目录及 data，再重新组装。')
const web=from('frontend-web','dist')
const renderer=from('frontend-desktop','dist','renderer')
const jar=from('backend-server','target','ocean-mooc-backend-0.0.1-SNAPSHOT.jar')
const read=p=>fs.readFileSync(p,'utf8')
const html=read(path.join(renderer,'index.html'))
const entry=html.match(/src="\.\/assets\/(index-[\w-]+\.js)"/)?.[1]
if(!entry||!fs.existsSync(jar)||!fs.existsSync(path.join(web,'index.html')))throw Error('请先构建后端、教师 Web 和学生端。')
const copy=(src,dst)=>{fs.mkdirSync(path.dirname(dst),{recursive:true});fs.cpSync(src,dst,{recursive:true})}
const dest=(...p)=>path.join(out,...p)
const original=process.argv[2]?path.resolve(process.argv[2]):null
if(original)for(const key of ['desktop/OceanMOOC.exe','node/node.exe','runtime/bin/java.exe'])fs.accessSync(path.join(original,key))
copy(jar,dest('backend','ocean-mooc-backend.jar'))
for(const name of ['launcher','media','tests','docs','OceanMOOC.cmd','test.cmd','start-web.cmd','00_先读我.txt','web/serve-prod.mjs','web/video.mjs'])copy(from('portable',name),dest(name))
if(original){
 for(const dir of ['runtime','node'])copy(path.join(original,dir),dest(dir))
 for(const f of fs.readdirSync(path.join(original,'desktop')))if(f!=='resources')copy(path.join(original,'desktop',f),dest('desktop',f))
}else{
 const electron=from('frontend-desktop','node_modules','electron','dist')
 if(fs.existsSync(path.join(electron,'electron.exe'))){
  copy(electron,dest('desktop'))
  fs.renameSync(dest('desktop','electron.exe'),dest('desktop','OceanMOOC.exe'))
 }
}
const app=dest('desktop','resources','app')
for(const dir of ['main','preload'])copy(from('frontend-desktop',dir),path.join(app,dir))
copy(from('portable','desktop','resources','app','package.json'),path.join(app,'package.json'))
copy(renderer,path.join(app,'dist','renderer'))
copy(web,dest('web','dist'))
for(const item of ['covers','handouts','coast.svg','demo.html','demo.js'])copy(from('portable','web','dist',item),dest('web','dist',item))
const learn=dest('web','dist','learn')
copy(renderer,learn)
for(const f of ['api-client.js','auth-service.js','student-service.js'])copy(from('frontend-desktop','main',f),path.join(learn,f))
const bridge=read(from('portable','web','dist','learn','bridge.js')).replace(/\.\/assets\/index-[\w-]+\.js/,'./assets/'+entry)
fs.writeFileSync(path.join(learn,'bridge.js'),bridge)
fs.writeFileSync(path.join(learn,'index.html'),html.replace('./assets/'+entry,'./bridge.js'))
// 浏览器版与 Electron 版共用渲染器。按便携包的差异替换环境说明。
for(const f of fs.readdirSync(path.join(learn,'assets')).filter(x=>x===entry||/^HomeView-.*\.js$/.test(x))){
 const p=path.join(learn,'assets',f)
 fs.writeFileSync(p,read(p).replaceAll('学生桌面端','学生学习端').replaceAll(' · Electron ',' · ').replaceAll(' / Electron ',' / ').replaceAll(' / Chromium ',' / '))
}
console.log('已组装',out)
