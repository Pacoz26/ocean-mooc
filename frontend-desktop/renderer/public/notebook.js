// 学生桌面端与浏览器共用，不另建笔记库。复习时重新向后端请求定位权限。
const byId=id=>document.querySelector(`[data-testid="${id}"]`)
const delay=ms=>new Promise(resolve=>setTimeout(resolve,ms))
const api=()=>window.oceanApi.student
function make(tag,text,cls){
  const node=document.createElement(tag)
  node.textContent=text||''
  if(cls)node.className=cls
  return node
}
function clock(seconds){
  return [Math.floor(seconds/60),Math.floor(seconds%60)].map(n=>String(n).padStart(2,'0')).join(':')
}
async function pages(request){
  const items=[]
  for(let page=0;;page++){
    const result=await request({page,size:50})
    if(!result.ok)throw new Error(result.error.message)
    items.push(...result.data.items)
    if(page+1>=result.data.totalPages||!result.data.items.length)return items
  }
}
async function notebook(){
  if(document.querySelector('.book-modal'))return
  const dialog=make('dialog','','book-modal')
  const close=make('button','关闭','book-close')
  const search=make('input'), info=make('p','正在读取我的课程…'), list=make('div','','book-list')
  search.type='search'
  search.placeholder='搜索课程、视频或笔记正文'
  search.setAttribute('aria-label',search.placeholder)
  dialog.setAttribute('aria-label','我的笔记')
  dialog.append(close,make('h2','我的笔记'),search,info,list)
  document.body.append(dialog)
  close.onclick=()=>dialog.close()
  dialog.onclose=()=>dialog.remove()
  dialog.showModal()
  search.focus()
  const notes=[]
  let failed=0,busy=false
  function draw(){
    const key=search.value.trim().toLowerCase()
    const visible=notes.filter(note=>[note.subject,note.videoTitle,note.text].some(field=>field?.toLowerCase().includes(key)))
    info.textContent=`找到 ${visible.length} 条笔记`+(failed?` · ${failed} 门课暂时无法读取`:'')+'　点击笔记回到视频时间点'
    list.replaceChildren()
    for(const note of visible){
      const button=make('button','','book-result')
      button.append(make('strong',clock(note.timestampSeconds)+'　'+note.subject+'　/　'+note.videoTitle),make('span',note.text))
      button.onclick=async()=>{
        if(busy)return
        if(byId('note-draft')){info.textContent='请先保存或取消当前笔记草稿，再跳转。';return}
        busy=true
        try{
          const r=await api().notePlaybackTarget(note.id)
          if(!r.ok||!r.data.available){info.textContent=r.error?.message||r.data?.reason||'暂时不能播放该视频';return}
          const target=r.data
          const route=`#/courses/${target.courseId}/learn`
          if(location.hash.split('?')[0]!==route)location.hash=route+'?videoId='+target.videoId
          for(let count=0;count<100&&dialog.open;count++){
            await delay(120)
            if(location.hash.split('?')[0]!==route)break
            const player=document.querySelector('video')
            const item=byId('learn-video-item-'+target.videoId)
            if(!player||!item)continue
            if(player.src!==target.media.url){
              if(count===5||count===22)item.click()
              continue
            }
            if(player.readyState>=1){
              const original=byId('seek-note-'+note.id)
              player.pause()
              if(original)original.click()
              else player.currentTime=target.timestampSeconds
              // 等待原播放器完成异步校验和定位，防止用户立即新建笔记时捕获旧秒数。
              for(let retry=0;retry<100;retry++){
                await delay(80)
                if(!player.seeking&&Math.abs(player.currentTime-target.timestampSeconds)<0.3)break
              }
              if(Math.abs(player.currentTime-target.timestampSeconds)>=0.3){
                info.textContent='视频尚未定位，请稍后重试。'
                return
              }
              dialog.close()
              player.scrollIntoView({block:'center'})
              return
            }
          }
          info.textContent='未能加载原视频，请检查课程状态或稍后重试。'
        }catch(e){info.textContent=e.message}finally{busy=false}
      }
      list.append(button)
    }
  }
  search.oninput=draw
  try{
    const courses=await pages(p=>api().enrollments(p))
    for(const course of courses){
      if(!dialog.open)return
      try{
        const rows=await pages(p=>api().notes({...p,courseId:course.courseId}))
        for(const row of rows)notes.push({...row,subject:course.courseName})
      }catch{failed++}
    }
    notes.sort((a,b)=>Date.parse(b.updatedAt)-Date.parse(a.updatedAt))
    draw()
  }catch(e){info.textContent=e.message}
}
document.addEventListener('click',event=>{
  if(event.target.closest('[data-testid="nav-notes"]'))notebook()
})
document.addEventListener('keydown',event=>{
  if(event.repeat||event.isComposing||event.ctrlKey||event.altKey||event.metaKey||event.key.toLowerCase()!=='n')return
  if(event.target.closest('input,textarea,select,[contenteditable],dialog')||byId('note-draft')||document.querySelector('dialog[open]'))return
  const button=byId('new-note')
  if(button&&!button.disabled){
    event.preventDefault()
    button.click()
    requestAnimationFrame(()=>byId('note-textarea')?.focus())
  }
})
