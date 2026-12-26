import {backup} from 'node:sqlite'
import {mkdirSync,existsSync} from 'node:fs'
import {data,db,dir} from './core.js'
if(!db.prepare('SELECT 1 FROM user_account').get())throw Error('请先运行项目初始化数据')
mkdirSync(dir+'backup',{recursive:true})
const target=dir+'backup/mooc-'+Date.now()+'.db'
if(existsSync(target))throw Error('备份已存在')
await backup(db,target)
db.close()
console.log('已备份至 '+target)
