# 海大 MOOC 本机接口

默认源为 http://127.0.0.1:8765 。请求前缀为 /api。写请求采用 application/json，DELETE 也要提供 JSON 对象。登录后以 Authorization 请求头传递 Bearer 和空格及返回的 token。服务端按会话判断用户与角色。成功响应包含 ok、message、data，失败时 ok 为 false，message 给出原因。CSV 和视频直接返回文件流。

## 详细设计第 2.3 节对应关系

|方法及路径|字段与约束|返回内容|
|---|---|---|
|POST /auth/login|account、password、role，角色为 student、teacher、admin|token、id、name、role|
|GET /courses|keyword、category、page、size，分页上限 100|items、categories、total、page|
|POST /enrollments|cid 为课程 ID|uid、cid、joined|
|PUT /progress|cid、chapter、vid、pos、start、stop、spent、requestId|事件 id|
|POST /notes|cid、chapter、vid、pos、body、requestId|笔记 id、version|
|POST /exercises/{id}/submit|answers 从 0 开始的选项下标数组、requestId|id、score、total、feedback|
|POST /teacher/courses|title、intro、category、cover、rights、chapters，参见 courses.js 中 save|课程详情及 version|
|POST /admin/reviews/{id}/decision|审核记录编号，decision 取通过或驳回，comment 为意见|课程 id|
|GET /teacher/courses/{id}/analytics|from、to、className 可空，format=csv 下载文件|选课名单、视频分项、练习得分与汇总|

cid、chapter、vid 对应课程、章、视频小节编号，使用 JSON 数字。pos 对应 videoTimeSec 或 lastPositionSec，单位秒，可保留小数。start、stop 是实际播放区间的两端，spent 是折算倍速后的实际时长。手动定位时三处位置相同且 spent 为 0。requestId 由客户端生成，重试时应原样重发。离线队列使用同源浏览器 localStorage，按用户编号和账号分隔，不提供本地加密。

## 配套接口

- POST /auth/register 接收 account、email、name、password、className，只创建学生。GET /me 查看当前身份，POST /auth/logout 结束会话。
- GET /courses/{id} 按角色返回大纲或完整详情。对未选课学生隐藏视频地址和题目，对已选课学生隐藏标准答案和解析。GET /media/{vid} 在 /api 前缀之外，复用登录请求头，仅提供内置测试片。
- GET /personal 返回个人累计、日、近 7 天和 30 天的记录。GET /notes 可按 cid 过滤。GET、PUT、DELETE /notes/{id} 查询、修改或删除本人笔记，修改传 body、version，删除传 version。GET /answers/{id} 查询本人答卷。
- GET /teacher/office 与 GET /admin/office 提供各自工作台。PUT /teacher/courses/{id} 保存草稿，POST /teacher/courses/{id}/submit 和 /revise 分别提交与修订，均需当前 version。
- POST /admin/courses/{id}/visibility 传 version 切换已发布和已下架。POST /admin/users/{id} 的 action 可为冻结、解冻、授权教师、撤销教师。POST /admin/categories 传 name、parent，DELETE /admin/categories/{id} 删除无引用分类。
- GET /health 返回服务标识。社区和运营扩展路径 /community、/operations 仅返回 501。
- 常见失败状态有 400 参数不合规、401 会话无效、403 角色不符或未选课、404 非本人资源或记录不存在、405 方法错误（登录与注册）、409 版本或状态冲突、415 请求格式不支持。

## 数据一致性

课程、审核、审计日志一起提交，任何写入失败均回滚。待审和已发布内容只读，已下架只允许按原版恢复，防止修改旧视频后错误关联历史笔记。课程章、视频按编辑器中数组顺序保存，草稿修改时重建子项，发布后固定编号。学习进度以事件明细存储，在读取时合并重叠区间。适合课堂规模。规模扩大后可以增加分段汇总表、独立任务队列与数据保留策略。
