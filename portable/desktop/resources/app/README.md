# Ocean MOOC Windows 学生端(免安装包)发布与运维说明

- 应用名:`ocean-mooc-desktop`,版本 `0.1.0`,Electron `45.8.2`(Chromium `156.0.8078.159`,Node `24.x`)。
- 产物目录:`frontend-desktop/release/OceanMOOC-win32-x64/`,入口 `OceanMOOC.exe`;压缩包 `frontend-desktop/release/OceanMOOC-win32-x64.zip`(如本机有 PowerShell/zip 可用)。
- 重新生成:

```bash
cd frontend-desktop
npm ci
npm run build
npm run package
```

## 1. 安装 / 升级 / 卸载

- **免安装**:解压 `OceanMOOC-win32-x64.zip`(或复制整个目录)到任意可写目录,直接运行 `OceanMOOC.exe`;无需 Node/浏览器/开发服务器。
- **升级**:退出旧版后替换整个目录(保留 `%APPDATA%/ocean-mooc-desktop/` 下会话与缓存即可保留登录态/本地恢复缓存);或在启动前通过环境变量/config 指向新后端。升级后核对 `resources/app/build-info.json` 版本与数据库迁移版本匹配。
- **卸载**:退出应用并删除安装目录;如需清除本机登录态与缓存,删除 `%APPDATA%/ocean-mooc-desktop/`(含 `session.json` 与 Chromium 缓存)。`session.json` 仅保存经 Electron `safeStorage` 加密的令牌,明文令牌不落盘。
- 本包未签名、无自动更新;正式发布需在 Windows 代码签名后分发,并保留旧版本目录以便回退。

## 2. 运行时配置(进程环境变量)

| 变量 | 说明 |
| --- | --- |
| `OCEAN_API_BASE_URL` | 后端 origin,默认 `http://localhost:8080`;生产应使用 HTTPS 域名。main 进程直接向该 origin 发请求,渲染层拿不到 token。 |
| `OCEAN_AUTHORIZED_VIDEO_URL` | A-P 播放器唯一授权源(HTTPS/http);留空显示“未配置授权视频源” |
| `OCEAN_AUTHORIZED_VIDEO_TITLE` | 授权视频显示标题 |
| `OCEAN_ALLOW_SELF_SIGNED_DEMO` | 仅本地 demo 为 `true`:只对已配置视频源同 origin 的 loopback 自签证书放行,生产不得开启 |

`OCEAN_API_BASE_URL` 指向真实后端后,独立运行时应完成:登录(学生)、课程中心/学习页、授权视频播放、时间戳笔记保存、退出/重启恢复会话、进度恢复、测验与学习记录;无需 Vite dev。

## 3. 窗口、缩放与安全边界

- 窗口默认 `1180x800`,最小 `960x640`;单实例锁,二次启动聚焦已有窗口;关闭后重开恢复加密会话与上次路由。
- 常用缩放:`Ctrl/Cmd + +`/`=` 放大,`Ctrl/Cmd + -` 缩小,`Ctrl/Cmd + 0` 复位;范围 `0.8x`–`1.5x`。
- 仅允许加载打包 `dist/renderer/index.html`(或显式 `OCEAN_DEV_SERVER_URL` 开发 origin);`will-navigate`、`will-redirect`、`setWindowOpenHandler` 拒绝其他导航/弹窗。
- 外链只能通过 `system:openExternal` 打开 `http/https` 且不含用户名密码的 URL;`file:`、`javascript:`、`data:` 等被拒绝;渲染层 `nodeIntegration=false`、`contextIsolation=true`、`sandbox=true`。
- 媒体解码依赖 Electron 内置 Chromium 编解码;本地 W1-07 样例为 H.264/AAC MP4。失败时显示错误码并保留笔记,可重试。
