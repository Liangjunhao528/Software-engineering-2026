# 声动 · 议行前端

Vue 3 + Vite + TypeScript + Pinia + Vue Router + Element Plus 实现的会议行动项工作台。当前版本已与 `backend/` 的真实 Spring Boot 服务完成联调，不再是独立骨架。

## 启动（真实后端）

前置：Node.js 20+、pnpm、MySQL 已启动、后端已在 `8080` 运行。

```powershell
pnpm install --node-linker=hoisted --frozen-lockfile
pnpm dev
```

打开 `http://localhost:5173`。默认 `VITE_USE_MOCK` 未设置，即真实后端模式；Vite 将 `/api` 代理到 `http://localhost:8080`。

> 必须使用 `--node-linker=hoisted`：pnpm 默认 junction 布局在 Windows 上会让 Vite 包内的空 `node_modules` 遮蔽 `rollup`/`esbuild`。若仍报错，删除 `node_modules` 后重装。

演示账号：

- 普通用户：`demo / Demo@123`
- 管理员：`admin / Admin@123`

## 本地 Mock（无后端演示）

```powershell
pnpm dev:mock
```

Mock 模式会在页面显示“本地模拟数据”，数据保存在浏览器 localStorage；首次含会议 101、行动项 501—504、追问 301—303。Mock 只用于页面演示，不代表真实 Agent 结果。重置：删除 localStorage 的 `meetingaction.mock.v1`。

## 环境变量

| 变量 | 默认 | 说明 |
|---|---|---|
| `VITE_USE_MOCK` | `false` | `true` 时使用本地 Mock |
| `VITE_API_TARGET` | `http://localhost:8080` | Vite 开发代理目标 |

需要固定配置时复制 `.env.example` 为 `.env.development`。

## 已实现

- 登录、持久登录、退出、401 处理、管理员路由控制。
- 工作台统计、最近会议、今日待办、Agent 健康。
- 会议列表分页、状态筛选、标题本地过滤；新建会议与契约校验。
- 整理进度轮询、刷新恢复、失败/完成/离开页面停止。
- 四段纪要、空段、原文引用定位。
- 行动项编辑、确认、批量确认、开始/完成/取消、`ACTION_003` 冲突提示。
- 追问回答/跳过与行动项联动。
- Markdown 文件下载。
- 管理员统计、7 日趋势、模型占比、最近运行。
- 桌面布局、手机卡片、抽屉导航。

## 构建与测试

```powershell
pnpm build
pnpm format:check
# 另开终端运行 pnpm dev:mock 后：
pnpm test:e2e
pnpm test:edges
```

`src/api/schema.d.ts` 已随仓库提交，首次 clone 不需要额外生成即可 `pnpm dev`。`pnpm build` 会先从 `../api/openapi.yaml` 重新生成该文件；改契约后请运行 `pnpm gen:api` 并一起提交，不要手改生成文件。浏览器测试使用本机 Chrome；截图与 JSON 记录在 `docs/evidence/`。

## 契约与联调

- 唯一契约：`../api/openapi.yaml`，OpenAPI 3.0.3，`info.version 0.2.1`，SHA256 `63E1C4E49EAA4B5F1E522B8549058EB8546F6C7904CEF468CD5438F1486FFC3C`。
- 2026-12-06 03:10 已用真实后端完成浏览器验收：错误密码、demo 登录、工作台、会议列表、新建会议、异步整理、四段纪要、行动项、导出 Markdown、admin 登录与后台统计全部通过；无页面异常、无 5xx。
- 证据：`docs/evidence/` 下的截图，以及 `docs/implementation-notes.md` 的联调记录。

## 已知边界

- 失败任务重试按钮、后台用户列表未做前端页面；后端接口已提供。
- 会议标题搜索为分页拉取后本地过滤，数据量大时应由契约增加服务端 `keyword`。
- Element Plus 全量引入导致主包体积约 1.1 MB（gzip 378 KB），不影响构建与演示。
- 前端不修改契约、不修改后端；字段变更必须先改 OpenAPI 并重新生成类型。
