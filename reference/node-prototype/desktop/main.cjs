// 先启动同一目录下的本机服务，桌面窗口复用学生页面。
const {app,BrowserWindow,dialog,shell,Menu}=require('electron')
const url='http://127.0.0.1:8765'
let win
app.whenReady().then(async()=>{
  try{
    const r=await fetch(url+'/api/health',{signal:AbortSignal.timeout(3500)})
    if((await r.json()).data.service!=='HaidaMOOC')throw Error()
  }catch{
    dialog.showErrorBox('海大 MOOC','请先在上级目录运行 start.bat，确认 8765 端口可用。')
    app.quit();return
  }
  win=new BrowserWindow({width:1420,height:930,minWidth:980,minHeight:660,title:'海大 MOOC',
    webPreferences:{sandbox:true,contextIsolation:true,nodeIntegration:false}})
  win.webContents.setWindowOpenHandler(({url})=>{
    if(url.startsWith('https://'))shell.openExternal(url)
    return {action:'deny'}
  })
  win.webContents.on('will-navigate',(e,dest)=>{if(new URL(dest).origin!==url)e.preventDefault()})
  Menu.setApplicationMenu(Menu.buildFromTemplate([{label:'学习窗口',submenu:[
    {label:'窗口置顶',type:'checkbox',accelerator:'Ctrl+Shift+T',click:item=>win.setAlwaysOnTop(item.checked)},
    {label:'全屏',role:'togglefullscreen'},{label:'重新载入',role:'reload'},{label:'关闭',role:'close'}
  ]}]))
  await win.loadURL(url+'/?desktop=student')
})
app.on('window-all-closed',()=>app.quit())
