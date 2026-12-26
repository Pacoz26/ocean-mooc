# 海大 MOOC 便携版源码工程

对应 OceanMOOC_desktop 0.1.0，原包构建时间 2026-12-26T01:52:46.114Z。原始交付包保持不变。本目录不包含用户数据库、运行日志、登录状态、node_modules 或运行时二进制文件。

## 工程入口

| 目录 | 用途与来源 |
|---|---|
| backend-server | 可编译的 Spring Boot 工程。pom.xml、24 个 SQL 和 4 个 YML 从交付 JAR 提取。131 个 Java 文件取自同项目仓库，重新构建后 231 个 class 逐字节相同。 |
| frontend-web | 教师和管理员 Vue 工程。来自同项目仓库，生产配置指定同源 API。重建的 56 个基础文件与原包相同。 |
| frontend-desktop | 学生端 Vue 工程、Electron 主进程及预加载。main、preload、笔记脚本和样式直接取自交付包。依据交付包差异在 App.vue 恢复笔记按钮，并在 CourseLearnView.vue 恢复 N 键提示。 |
| portable | 原包中的启动器、自测脚本、媒体、网页、Electron 应用文件、配置和数据库脚本。保留原始构建产物用于比对。不要直接在此目录启动，先组装。 |
| reference/decompiled-java | 从 JAR 直接反编译的 131 个 Java 文件。仅供审阅，编译时使用 backend-server。反编译无法恢复注释，枚举构造器存在签名警告。 |
| reference/node-prototype | 原包 docs 下附赠的独立 Node 原型，单独解压存放。 |
| verification | 原包与重建结果的 SHA-256 核对表、测试摘要和运行记录。 |
| assemble.mjs | 新增的组装工具。使用重建后的 JAR 和 Vue 文件生成交付目录，并更新浏览器学生端的入口文件名和环境说明。 |

## 从源码构建

使用 Windows x64、JDK 21、Maven 3.10、Node.js 24 与 npm。首次安装依赖需要网络或本地缓存。用 PowerShell 在本目录执行以下命令，每步成功后再继续。

```powershell
mvn -f backend-server/pom.xml -DskipTests package
npm.cmd --prefix frontend-web ci
npm.cmd --prefix frontend-web run build
npm.cmd --prefix frontend-desktop ci
npm.cmd --prefix frontend-desktop run build
node assemble.mjs "D:\Documents\Vscode projects\ocean-mooc\OceanMOOC_desktop"
```

最后一行的参数是原始便携包目录，组装工具只从中取 Java、Node 和 Electron 运行时。若原包已移动，请修改该参数。也可以省略参数，使用系统 Java、Node 和 npm 安装的 Electron。省略参数的方式未单独验证。输出目录已存在时，工具会停止以免覆盖数据。

关闭占用 8080 和 4173 的旧实例后，在 out/OceanMOOC_desktop 里运行 test.cmd 做隔离自测，再运行 OceanMOOC.cmd 或 start-web.cmd。若要修改启动逻辑、浏览器端桥接和教学素材，分别编辑 portable/launcher、portable/web/dist/learn/bridge.js 和 portable/media。学生 UI 修改 frontend-desktop/renderer/src 下的 Vue 文件，快捷键和笔记面板修改 renderer/public 下的文件。

## 核验与限制

- 在隔离副本中用 JDK 21.0.12.1 和本机 Maven 依赖缓存完成打包。将重建 JAR 内的应用类、数据库迁移、配置和依赖逐项比对，结果见 verification/comparison.csv。整个 JAR 的 ZIP 时间及文件排列未要求相同。
- 前端使用原仓库同版本依赖副本构建。Web 103/103，学生端 64/64。前端测试代码来自配套仓库，便携包自身的 38 个场景另计。未从交付 JAR 提取 Java 单元测试。
- 在测试副本中把 8080 和 4173 分别改为 18839 和 14839，执行原包 38 个场景，全部通过。Edge 无头浏览器验证学生和教师登录、我的笔记、视频加载与 N 键新建笔记。没有在本次提取中验证原生 Electron 窗口启动。
- 包内没有 Vue 源文件和 source map。学生端为结合原仓库和交付包恢复的可编辑实现，重建后的资源名、作用域标识和压缩代码会变化。不能将其认定为逐字符恢复的原始源码。Java 编译结果一致也不能证明注释及源码格式相同。
- 保留交付版本本身的行为，本次未修复原测试报告中的业务问题。演示账号和配置仅适用于本地课堂环境。