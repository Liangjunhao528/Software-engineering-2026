# 实现约束与联调记录

## 最终状态

前端 P0 范围已完成，并在 2026-12-06 03:10 与真实后端完成浏览器验收。团队仓库最终结构为 `alpha/api`、`alpha/backend`、`alpha/frontend`；本目录是可独立启动的前端成品，不再依赖 Mock 才能演示主链路。

技术栈：Vue 3 + Vite + TypeScript + Pinia + Vue Router + Element Plus。后端为 Spring Boot 3 + MyBatis-Plus + Flyway + MySQL；前端不修改后端代码，不修改接口契约，不改端口。

## 契约

- 唯一事实源：`../api/openapi.yaml`，OpenAPI 3.0.3，info.version `0.1.0`。
- SHA256：`48EEA5F53E94A8BD1EBD6C5131BC05DC8EA345F1DA4F2B0D838C600327FAD475`。
- 启动或构建时由 `openapi-typescript` 生成 `src/api/schema.d.ts`，生成文件不手改。
- 前端默认 `VITE_USE_MOCK=false`，走 `/api` 代理到 `http://localhost:8080`；网络失败不会静默回退 Mock。

## 契约与任务说明的差异处理

| 项目 | 实际契约与实现 |
|---|---|
| 新建时间 | 使用 `meetingDate` 日期，非文档示意的 `meetingTime` |
| 原文 | `rawText` 必填，20—20000 字 |
| 标题 | 1—120 字 |
| 时长 | 整数 1—1440 分钟 |
| 成员 | 最多 50 人，字段 `name/alias` |
| 负责人编辑 | 发送数字 `ownerMemberId`，不发送 `ownerName` |
| 追问 | `actionItemId`；类型 `OWNER_MEMBER_ID/DEADLINE/TASK`；选项 `{value,label}` |
| 行动项命令 | `UPDATE/CONFIRM/CANCEL/START/DONE` |
| 标题搜索 | 契约仅声明 page/size/status；前端分页取齐后本地筛选，不发送未约定 keyword |
| 会议列表完成率 | 契约没有 done 字段，不推算假完成率；列表显示行动项数/待确认数，工作台与行动项页显示接口完成率 |
| 进度轮询 | 每次请求完成后 1.5 秒调度，避免重叠 |
| 导出 | 接口返回 `{fileName,contentType,content}`，前端生成 Blob 下载，不依赖服务端文件 URL |

## 真实后端联调结果

环境：MySQL 9.7（3306）、Spring Boot（8080）、Vite（5173），Chrome 147 headless。

已通过：

1. 错误密码返回 `AUTH_001`，页面提示“用户名或密码错误”。
2. `demo / Demo@123` 登录，工作台统计、最近会议、今日待办正常。
3. 会议列表加载、状态字段、分页正常。
4. 新建会议（含 7 行原文），返回 201 并跳转详情。
5. 开始整理，轮询到 `READY`，四段纪要正常展示。
6. 行动项与追问页正常展示，`confirmable/blockReasons` 与按钮状态一致。
7. 导出 Markdown 成功下载 `会议标题-纪要.md`。
8. 退出后 `admin / Admin@123` 登录，`/admin` 统计、7 日趋势、模型占比、最近运行正常。
9. 浏览器控制台无应用异常，网络无 5xx。

证据：`docs/evidence/01-login.png` 至 `08-admin.png`；真实联调截图保存在 `../../docs/evidence/real-backend/`（登录、工作台、列表、新建、就绪、纪要、行动项、后台）。

## 已知边界

- 失败任务重试按钮、后台用户列表未做前端页面；后端接口已提供，属于 P1。
- 标题搜索是客户端过滤，数据量大时应由契约增加服务端 `keyword`。
- Element Plus 全量引入，主包约 1.1 MB（gzip 378 KB），不影响演示。
- Mock 模式仍保留，用于无后端时演示； Mock 摘要不是真实 Agent 结果。
- 不包含 vlog、PPT、博客正文；这些由团队交付文档单独维护。

## 新建会议追问修复

本地模拟新增规则提取：识别“我负责”“我也负责”“还需要整理/准备/完成”等明确任务，按发言人匹配参会成员；缺负责人或有效截止日期时生成追问。回答沿用原有接口并更新行动项。只支持有限明确句式，不代表真实模型理解。未识别到任务时不伪造任务。

旧自建会议首次读取时补充规则结果，保留原有任务和回答；预置会议 101 不迁移。成员来自当前会议，与注册账号无关。原接口与端口保持不变。

回归测试：在模拟服务启动时运行 `node tests/questions.cjs`，覆盖新建两人会议、负责人追问、补全前拦截、界面回答、确认、刷新持久化和旧数据不重复迁移。

## 0.2.0 强制补全

会议整理后若 AI 自查存在信息缺口，状态为 `CLARIFYING`。详情页自动打开不可关闭的“请先补全会议信息”抽屉：遮罩、ESC、关闭按钮均被禁用，强制模式下没有“跳过”。逐条回答负责人/截止时间，或对“结论无行动项”回答“没有”/补充行动项；全部补全后后端自动置 `READY`，抽屉关闭。信息完整时整理后直接 `READY`，不弹窗。
