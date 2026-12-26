import {DatabaseSync} from 'node:sqlite'
import {readFileSync,mkdirSync} from 'node:fs'
import {randomBytes,createHash,scryptSync,timingSafeEqual} from 'node:crypto'
import {fileURLToPath} from 'node:url'

export const dir = fileURLToPath(new URL('../',import.meta.url))
export const data = process.env.HAIDA_DATA || dir+'data'
mkdirSync(data,{recursive:true})
export const db=new DatabaseSync(data+'/mooc.db')
db.exec(readFileSync(dir+'server/schema.sql','utf8'))
export const all=(sql,...p)=>db.prepare(sql).all(...p)
export const get=(sql,...p)=>db.prepare(sql).get(...p)
export const run=(sql,...p)=>db.prepare(sql).run(...p).lastInsertRowid
export const now=()=>new Date().toISOString()
export const digest=s=>createHash('sha256').update(s).digest('hex')
export const log=(uid,action,target,detail='')=>run('INSERT INTO operation_log VALUES(NULL,?,?,?,?,?)',uid,action,String(target),detail,now())

// 路由中的写操作同步完成，业务记录与日志在同一事务提交。
export function transaction(fn){
  db.exec('BEGIN IMMEDIATE')
  try {const result=fn();db.exec('COMMIT');return result}
  catch(e){db.exec('ROLLBACK');throw e}
}
export function check(ok,message='参数格式不正确',status=400){
  if(!ok) throw Object.assign(new Error(message),{status})
}
export function str(s,n=128,empty=false){
  check(typeof s==='string' && s.length<=n && (empty||s.trim()),'请填写有效文本，长度不超过'+n+'字')
  return s.trim()
}
export function num(v,max=1e8,min=0){
  check(Number.isFinite(v)&&v>=min&&v<=max,'数值超出范围')
  return v
}
export function array(a,max=40){
  check(Array.isArray(a)&&a.length<=max,'列表格式不正确或超出数量限制')
  return a
}
export function object(o){check(o&&typeof o==='object'&&!Array.isArray(o));return o}
export function role(u,r){check(u.role===r,'当前身份没有此权限',403)}
export function found(row){check(row,'记录不存在或无权访问',404);return row}
export function state(ok){check(ok,'状态或版本已变更，请刷新后再试',409)}
export function password(s){
  check(typeof s==='string'&&s.trim()&&Buffer.byteLength(s)>=6,'密码至少 6 字节')
  check(Buffer.byteLength(s)<=72,'密码过长，最多 72 字节')
  let salt=randomBytes(16).toString('hex')
  return salt+':'+scryptSync(s,salt,32).toString('hex')
}
export function auth(action,b){
  const a=str(b.account,64)
  if(action==='register'){
    check(/^[a-zA-Z0-9_]{3,32}$/.test(a),'账号限 3–32 位字母、数字或下划线')
    const email=str(b.email,128)
    check(/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email),'邮箱格式不正确')
    const id=run('INSERT INTO user_account(account,email,name,className,hash) VALUES(?,?,?,?,?)',
      a,email,str(b.name,32),str(b.className??'',32,true),password(b.password))
    run("INSERT INTO user_role VALUES(?,'student')",id)
    return {id}
  }
  check(typeof b.password==='string'&&Buffer.byteLength(b.password)<=72)
  const user=get('SELECT * FROM user_account WHERE account=? OR email=?',a,a)
  check(user,'未找到该账号',401)
  const [salt,hash]=user.hash.split(':')
  check(timingSafeEqual(Buffer.from(hash,'hex'),scryptSync(b.password,salt,32)),'账号密码不匹配',401)
  check(!user.frozen,'账号已冻结',403)
  const r=str(b.role||'student')
  check(get('SELECT 1 FROM user_role WHERE uid=? AND role=?',user.id,r),'未找到该身份的账号',403)
  const token=randomBytes(32).toString('hex')
  run('DELETE FROM session WHERE expires<=?',Date.now())
  run('INSERT INTO session VALUES(?,?,?,?)',digest(token),user.id,r,Date.now()+86400000)
  return {token,id:user.id,name:user.name,role:r}
}
export function identify(token){
  const u=get(`SELECT a.id,a.name,a.account,s.role,a.frozen FROM session s JOIN user_account a ON a.id=s.uid
    JOIN user_role r ON r.uid=s.uid AND r.role=s.role WHERE digest=? AND expires>?`,digest(token),Date.now())
  check(u,'请重新登录',401)
  check(!u.frozen,'账号已冻结',403)
  return u
}
// 同一用户、同一请求号只写一次。拒绝用旧编号覆盖另一份正文。
export function once(uid,path,b,fn){
  const key=str(b.requestId,100),signature=digest(path+JSON.stringify(b))
  const old=get('SELECT * FROM receipt WHERE uid=? AND key=?',uid,key)
  if(old){
    check(signature===old.signature,'请求号已用于不同内容',409)
    return JSON.parse(old.response)
  }
  const r=fn()
  run('INSERT INTO receipt VALUES(?,?,?,?)',uid,key,signature,JSON.stringify(r))
  return r
}
