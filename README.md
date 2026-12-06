# MeetingAction Alpha 冲刺

“声动 · 议行”团队项目 Alpha 成品：会议文字 → 四段纪要（议题/结论/争议/待确认）→ 行动项 → AI 自查 →（有缺口）待补全提醒（可回答/跳过/稍后继续）→ Markdown 导出 → 工作台/管理后台。

本目录是最终工程：`api/` 为契约，`backend/` 为 Spring Boot 服务，`frontend/` 为完整 Vue 3 应用；团队提交快照另存于工作区 `最终成品/`（不纳入本仓库）。

## 目录

```
alpha/
├── api/                 # OpenAPI 3.0.3 契约、示例、CHANGELOG
├── backend/             # Spring Boot 3.3.5 + MyBatis-Plus + Flyway + MySQL
├── frontend/            # Vue 3 + Vite + TypeScript + Pinia + Element Plus
├── ops/                 # 本地/容器化部署说明
├── scripts/smoke.ps1    # 14 步端到端冒烟
├── docs/                # 每日日志、联调记录、验收证据
└── README.md
```

## 环境

- JDK 17+（本机 JDK 21）
- Maven 3.9+
- MySQL 8.0+（本机 MySQL 9.7）
- Node.js 20+、pnpm 11+
- 可选：Docker（仅 `ops/docker-compose.yml` 参考，本次未实际拉起）

## 启动（本地开发，推荐）

### 1. 建库

```powershell
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS meetingaction DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

### 2. 启动后端

```powershell
cd backend
$env:DB_USER="root"
$env:DB_PASSWORD="你的密码"   # 本机默认 root/root
mvn spring-boot:run
```

启动时由 `FlywayConfig` 自动执行 `db/migration/V1__schema.sql`、`V2__seed.sql`。健康检查：

```powershell
curl.exe http://localhost:8080/api/health
# {"status":"UP","service":"meetingaction"}
```

Swagger UI：`http://localhost:8080/swagger-ui/index.html`。

### 3. 启动前端

```powershell
cd frontend
pnpm install --node-linker=hoisted --frozen-lockfile
pnpm dev
```

打开 `http://localhost:5173`。Vite 将 `/api` 代理到 `http://localhost:8080`。

> 若仍报 `Cannot find package 'rollup'/'esbuild'`，删除 `node_modules` 后重新执行上面的安装命令；这是 pnpm junction 布局问题，不是项目代码问题。

### 4. 登录

| 账号 | 密码 | 角色 |
|---|---|---|
| `demo` | `Demo@123` | USER，梁峻豪 |
| `wangjinsong` | `Demo@123` | USER，王劲松 |
| `admin` | `Admin@123` | ADMIN |

演示脚本：登录 `demo` → 工作台 → 会议空间 → 打开“11月项目周会”或新建会议 → 开始整理 → 若显示“待补全”，追问抽屉会自动打开；可以逐条回答，也可以点“跳过”、遮罩、ESC 或关闭按钮先退出，之后用“继续补全”重开 → 关闭最后一条追问后自动“已就绪” → 四段纪要 → 行动项确认/编辑 → 导出 Markdown；再用 `admin` 看管理后台。

## 无后端演示（Mock）

```powershell
cd frontend
pnpm install --node-linker=hoisted --frozen-lockfile
pnpm dev:mock
```

页面会标记“本地模拟数据”，数据在 localStorage。Mock 只用于页面演示，不是真实 Agent 结果。

## 环境变量

| 变量 | 默认 | 说明 |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/meetingaction?...` | JDBC 地址 |
| `DB_USER` | `root` | 数据库用户 |
| `DB_PASSWORD` | `root` | 数据库密码 |
| `JWT_SECRET` | 本地占位值 | 生产必须替换为 ≥32 字节随机串 |
| `AGENT_MODE` | `mock` | `mock` / `rule` / `llm` |
| `AGENT_BASE_URL` | 空 | `llm` 模式下的 Dify/兼容接口地址 |
| `VITE_USE_MOCK` | `false` | 前端是否走本地 Mock |
| `VITE_API_TARGET` | `http://localhost:8080` | Vite 代理目标 |

## 智能体三种模式

- `mock`：默认，读取 `backend/src/main/resources/agent-output.json`，固定四段纪要、4 个行动项、3 个追问，用于联调/演示。
- `rule`：本地规则抽取，无外部依赖。
- `llm`：调用 `AGENT_BASE_URL`，60 秒超时；失败自动回退 `rule`，仍不合法返回 `AGENT_002`。

模型调用在数据库事务外；JSON 校验通过后才在短事务里写纪要、行动项、追问。若自查仍有 OPEN 追问，会议置 `CLARIFYING`（待补全）；用户可以回答、跳过或稍后继续，最后一条追问关闭后自动置 `READY`；未补齐的行动项保留待确认，不阻塞会议。无缺口时直接 `READY`，不弹追问。

## 验证

```powershell
# 后端单测
cd backend
mvn test

# 后端启动后，仓库根目录跑 14 步冒烟
powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1

# 前端类型检查 + 生产构建
cd frontend
pnpm build
```

2026-12-06 已完成真实后端浏览器验收：登录、工作台、列表、新建、异步整理、四段纪要、行动项、导出、admin 后台全部通过；无页面异常、无 5xx。补充验收：有缺口时进入“待补全”，追问抽屉自动打开，但可通过遮罩/ESC/关闭按钮/“跳过”退出，最后一条关闭后自动“已就绪”；无缺口会议不弹窗。

## 已知范围

- 已实现：登录、会议、异步整理、纪要、行动项、追问、导出、工作台、管理端统计。
- 后端提供但前端未做页面：失败任务重试、管理员用户列表。
- 未实现：服务端退出登录、通知列表、手动新增行动项、独立运行日志查询、多租户。
- 会议标题搜索为前端分页过滤；数据量大时应由契约增加服务端 `keyword`。
