import fs from 'node:fs'
import {pipeline} from 'node:stream'
// 只提供编号固定的演示视频。支持播放器拖动、笔记回跳所需的单段 Range。
export function sendVideo(req,res,name){
  const file=new URL('../media/'+name,import.meta.url)
  const size=fs.statSync(file).size
  const range=req.headers.range
  let start=0,end=size-1
  const headers={'Accept-Ranges':'bytes','Content-Type':'video/webm','Cache-Control':'no-cache'}
  if(range){
    const parts=/^bytes=(\d*)-(\d*)$/.exec(range)
    if(parts?.[1]){
      start=Number(parts[1])
      if(parts[2])end=Math.min(end,Number(parts[2]))
    }else if(parts?.[2])start=Math.max(0,size-Number(parts[2]))
    else start=size
    if(start>end)return res.writeHead(416,{'Content-Range':'bytes */'+size}).end()
    headers['Content-Range']=`bytes ${start}-${end}/${size}`
  }
  res.writeHead(range?206:200,{...headers,'Content-Length':end-start+1})
  if(req.method==='HEAD')return res.end()
  pipeline(fs.createReadStream(file,{start,end}),res,()=>{})
}
