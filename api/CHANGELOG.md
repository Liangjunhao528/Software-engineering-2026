# API 契约变更记录

本文件记录 `openapi.yaml` 的**对外契约**变化。规则：

1. 先改 YAML，再改本文件，最后通知前端；
2. 破坏性变更必须升 `info.version` 的 minor（0.x 阶段）并同步 `schema.d.ts`；
3. 只加可选字段/新接口，升 patch；
4. 每次合并到 `main` 前，CI 跑 `openapi-diff`（或人工对照本文件）。

## 0.2.1 — 2026-12-06

追问改为“提醒 + 可退出”，不再强制用户答完全部问题。

### 行为变化

- `POST /api/questions/{id}/skip` 在 `CLARIFYING` 下也允许调用，返回 200；最后一条 OPEN 追问被跳过或回答后，会议推进为 `READY`。
- 会议是否 `READY` 只看是否还有 OPEN 追问，不再要求所有行动项都补齐负责人/截止时间；未补齐的行动项保留“待确认”状态，可稍后继续补。
- 关闭最后一条追问后，不再自动重新生成“缺负责人/截止时间”问题，避免用户跳过一条又出现一条。

### 兼容性

- 路径、字段、状态枚举均不变；仅行为放宽。
- 前端应把追问抽屉改为可关闭/可跳过，并保留“继续补全”入口。

## 0.2.0 — 2026-12-06

新增“整理后补全闸门”：有未确定信息时会议停在 `CLARIFYING`，用户必须回答追问，全部补全后才进入 `READY`。

### 新增

- `MeetingStatus.CLARIFYING`：整理完成但仍有 OPEN 追问，或活跃行动项缺负责人/截止时间。
- `ProgressResponse.clarifying`：前端据此停止轮询并打开强制补全弹窗。
- `QuestionField.MISSING_ACTION`：结论没有对应行动项时生成的会议级追问；`Question.actionItemId` 为 `null`。
- `QuestionAnswerResponse.meetingStatus`、`remainingQuestions`：回答后直接告知会议是否已就绪、还剩多少追问。
- `Question.actionItemId`、`AppliedTo.actionItemId` 允许 `null`，支持会议级追问。

### 行为变化

- `POST /api/meetings/{id}/process` 完成后，若无任何追问，会议仍直接 `READY`；若有追问，进入 `CLARIFYING`。
- `CLARIFYING` 状态下，回答最后一条追问后由后端自动校验并推进 `READY`，不需要额外的“完成”接口。
- `CLARIFYING` 状态下 `POST /api/questions/{id}/skip` 返回 `409 MEETING_006`，强制回答，避免跳过造成纪要缺口。
- 回答 `MISSING_ACTION` 时，`answer` 填行动项内容；填“无/没有/不需要/none/no/no_action”表示确认没有行动项。若补充了行动项，后端会自动再生成负责人/截止时间追问。
- `GET /api/meetings/{id}/progress` 的 `ready` 与 `clarifying` 互斥；兼容旧前端：只读 `ready` 的客户端会把 `CLARIFYING` 当作未完成。

### 兼容性

- 新增字段均为响应字段或可选请求字段，旧请求不需要改。
- 前端必须处理 `CLARIFYING`，否则会停在“整理中”或无法关闭弹窗。
- 数据库迁移 `V3__clarification_gate.sql` 允许 `clarify_question.action_item_id` 为空。

## 0.1.1 — 2026-12-06

修复“负责人未设置时没有追问”和“未选参会人无法添加负责人”。只加可选字段，向后兼容。

### 新增

- `ActionPatchRequest.ownerName`：可直接填写会议成员姓名或自定义姓名；传空串/null 表示清空；与 `ownerMemberId` 同时传时以 `ownerMemberId` 为准。
- `ActionItem` 的 `confirmable` 判定改为“负责人姓名与截止时间均非空”，自定义负责人也可确认。
- 追问契约行为补充：行动项缺负责人时，即使会议未选成员也生成 `OWNER_MEMBER_ID` 追问，`options` 可为空，前端用自由输入；缺截止时间时生成 `DEADLINE` 追问。
- `QuestionAnswerRequest.answer` 可填写自定义负责人姓名；匹配成员时绑定成员，否则保留姓名。

### 兼容性

- 现有 `ownerMemberId` 调用不变；新增字段均为可选。
- 前端需重新生成 `schema.d.ts`，并让行动项编辑支持自由输入负责人。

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
