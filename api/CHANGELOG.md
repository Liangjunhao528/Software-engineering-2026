# API 契约变更记录

本文件记录 `openapi.yaml` 的**对外契约**变化。规则：

1. 先改 YAML，再改本文件，最后通知前端；
2. 破坏性变更必须升 `info.version` 的 minor（0.x 阶段）并同步 `schema.d.ts`；
3. 只加可选字段/新接口，升 patch；
4. 每次合并到 `main` 前，CI 跑 `openapi-diff`（或人工对照本文件）。

## 0.1.0 — 2026-12-03

alpha 冲刺契约冻结版。对应冲刺计划 T0（12/3 10:30）。

### 新增

- 20 个 operation / 19 个 path：
  - 认证：`POST /api/auth/login`、`GET /api/auth/me`
  - 会议：创建、列表、详情、触发整理、进度、重试
  - 纪要：纪要、原文、行动项列表、改行动项、批量确认
  - 追问：列表、回答、跳过
  - 导出：`POST /api/meetings/{id}/export`
  - 工作台：`GET /api/dashboard/summary`（本期新增，设计稿 24 接口中没有）
  - 后台：`GET /api/admin/stats`、`GET /api/admin/users`
- 统一错误结构 `ApiError`，前端只按 `code` 分支。
- 统一分页结构 `{items,total,page,size}`，`page` 从 1 开始，`size` 默认 20、最大 100。
- `ActionItem.confirmable` 与 `ActionItem.blockReasons`：由后端计算，前端不自己推断能否确认。
- `ActionStats.completionRate`：`done / (confirmed + inProgress + done)`，分母为 0 返回 0。
- 每个 operation 的 2xx JSON 响应至少 1 个 `examples`，供 Prism 直接起 Mock。

### 决策与差异

- **成员可选**：`MeetingCreateRequest.members` 不是必填。设计文档 7.4 要求成员，原型 4.3 允许先建会后补；本期以原型为准，后端从原文说话人自动补成员。
- **导出返回内容**：`ExportResponse` 返回 `fileName/contentType/content`，不返回下载 URL。首期不做对象存储，前端用 Blob 下载；与设计文档的“导出任务 + URL”不同，已写进冲刺总结的“与设计的差异”。
- **重试与后台用户为 P1**：`POST /api/meetings/{id}/retry`、`GET /api/admin/users` 标记 P1；P0 不阻塞主链路。
- **暂不实现**：logout、手动补录行动项、通知列表/已读、后台运行日志（最近运行并入 `AdminStats.recentRuns`）。设计稿 24 接口中对应项不在本期 20 个 operation 内。
- **认证**：Bearer JWT HS256，2 小时；`login` 是唯一不需要 `bearerAuth` 的 operation；越权统一 404，避免泄露资源是否存在。
- **幂等**：创建会议支持 `Idempotency-Key`，60 秒内同 key 返回同一结果；本期只要求创建接口。

### 示例与夹具

- `examples/meeting-input.md`：标准会议“11月项目周会”，7 行原文、引用 P1—P7。
- `examples/agent-output.json`：LLM 标准输出，8 条纪要条目、4 个行动项、3 个追问。
- `examples/fixtures.json`：账号、会议、纪要、原文、行动项、追问、工作台的固定夹具。

### 兼容性

- 0.1.0 是首版，无向后兼容负担。
- 前端 `pnpm gen:api` 生成的 `src/api/schema.d.ts` 必须与本次 YAML 同 commit；类型不一致时以 YAML 为准。
- 后端 `springdoc` 的 `/v3/api-docs` 只用于对照，不作为契约源；差异记入本文件。
