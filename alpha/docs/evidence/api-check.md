# 后端 API 验收记录（2026-12-05）

> 历史记录：本文件对应 0.1.x 契约（整理后直接 READY）。0.2.x 新增 CLARIFYING、MISSING_ACTION 与可跳过的追问，最新行为见根 `README.md`、`api/CHANGELOG.md` 和 `frontend/docs/implementation-notes.md`。

环境：Windows 11 / JDK 21 / Spring Boot 3.3.5 / MySQL 9.7 / `AGENT_MODE=mock`。

## 认证

| 场景 | 结果 |
|---|---|
| `GET /api/health` | 200 `{"status":"UP","service":"meetingaction"}` |
| `POST /api/auth/login` demo/Demo@123 | 200 token/expiresIn/user |
| 错误密码 | 401 `AUTH_001` |
| 无 token 访问 `/api/auth/me` | 401 `AUTH_002` |
| demo 访问 `/api/admin/stats` | 403 `AUTH_004` |
| 禁用用户 | 403 `AUTH_003`（代码路径） |

## 会议与整理

- 创建：201，`status=DRAFT`；缺字段/未知字段 400 且 `details` 有字段名。
- 创建幂等：60 秒内相同用户 + 标题 + 日期 + 时长 + 原文，首次 201，重复 200 且返回同一 id。
- 列表：`{items,total,page,size}`；`size=101` → 400。
- 详情：不存在/非本人 → 404 `MEETING_004`。
- 整理：202；重复整理 409 `MEETING_005`；进度最终 `status=READY, stage=DONE, ready=true`。
- 失败路径：Agent 两次失败 → 会议 `FAILED`，进度 `errorCode=AGENT_002`（代码路径）。

## 纪要与行动项

- 种子会议 101：4 段（3/3/1/1），共 8 条；行动项 4 条，统计 `pending=2, confirmed=1, done=1, completionRate=0.5`。
- 新会议：4 段、4 行动项、3 追问；refs 均存在于本次转写。
- 确认：首次 200 / `CONFIRMED`；重复 409 `ACTION_003`；缺负责人 409 `ACTION_001`。
- 状态机：`CONFIRMED → START → IN_PROGRESS → DONE`；`DONE` 后更新 400 `ACTION_004`。
- 批量确认：部分成功，返回 `results/successCount/failedCount`。

## 追问与导出

- 3 条追问；按 `optionValue` 回答负责人后行动项 `confirmable=true`；回答截止日期后 `deadline` 更新；状态 `ANSWERED`。
- 导出：`POST /api/meetings/{id}/export`，`{"format":"MARKDOWN"}`，200，`contentType=text/markdown;charset=UTF-8`，内容含标题、四段纪要和行动项。

## 工作台与管理端

- 工作台：会议数、待确认行动项、完成率、近 5 场会议、今日待办、Agent 健康度。
- 管理端：用户数、会议数、Agent 运行数、成功率、7 日趋势（固定 7 个点）、模型占比、最近运行。
- 用户列表：分页、按关键词/角色/状态筛选，不返回密码哈希。

## 跨域与文档

- `OPTIONS /api/auth/login`，`Origin: http://localhost:5173` → 200，允许 `Authorization, Content-Type, Idempotency-Key` 与 GET/POST/PUT/PATCH/DELETE/OPTIONS。
- Swagger UI 可打开；`/v3/api-docs` 标题 `MeetingAction API`。

## 14 步冒烟

`scripts/smoke.ps1` 全部通过，原始输出见 `docs/evidence/smoke-2026-12-05.txt`。

## 契约复核（2026-12-05）

使用 `api/openapi.yaml` 的组件 schema 对真实响应做 JSON Schema 校验，并补测边界与错误分支：

- 响应体校验：33/33 通过（登录、会议、纪要、转写、行动项、追问、导出、工作台、管理端、5 类错误响应）。
- 边界/错误矩阵：43/43 通过（401/403/404/409、分页上限、创建字段边界、未知字段、DRAFT 读取、重复整理、行动项状态机、批量部分成功、追问关闭、导出格式）。
- 修复项：`ApiError.details` 为空时不再输出 `null`；DRAFT 会议转写返回 `MEETING_003`；非法 `action` 命令返回 `COMMON_400`；行动项命令在 OpenAPI 文档中输出枚举。
- 在线文档：`/v3/api-docs` 共 20 个 path（契约 19 个 + `/api/health`），20/20 契约操作均存在；`/v3/api-docs` 与 Swagger UI 可访问。
- 说明：`/api/health` 是任务要求的探活接口，不在契约 19 个 path 中；非契约方法（如 `GET /export`）不在本次契约校验范围。
