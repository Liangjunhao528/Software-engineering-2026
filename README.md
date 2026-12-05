# MeetingAction Alpha 冲刺

“会议行动项闭环”团队项目 Alpha 版本。后端按 `api/openapi.yaml` 契约实现，前端为同期骨架，不改动契约文件。

## 目录

```
alpha/
├── api/                 # 冻结的 OpenAPI 契约、示例、变更记录
├── backend/             # Spring Boot 3.3.5 + MyBatis-Plus + Flyway + MySQL
├── frontend/            # Vite + Vue 3 前端骨架（契约驱动）
├── ops/                 # 本地/容器化部署说明
├── scripts/smoke.ps1    # 14 步端到端冒烟脚本
└── docs/                # 每日日志、联调记录、验收证据
```

## 环境

- JDK 17+（本机使用 JDK 21）
- Maven 3.9+
- MySQL 8.0+（本机使用 MySQL 9.7）
- 可选：Node.js 20+ / pnpm（前端）

## 启动后端

```powershell
# 1. 建库（Flyway 会自动建表并写入种子数据）
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS meetingaction DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

# 2. 启动
cd alpha/backend
$env:DB_USER="root"
$env:DB_PASSWORD="你的密码"
mvn spring-boot:run
```

默认地址 `http://localhost:8080`，健康检查：

```powershell
curl.exe http://localhost:8080/api/health
# {"status":"UP","service":"meetingaction"}
```

可用环境变量：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/meetingaction?...` | JDBC 地址 |
| `DB_USER` | `root` | 数据库用户 |
| `DB_PASSWORD` | `root` | 数据库密码 |
| `JWT_SECRET` | 本地占位值 | 生产必须替换为 ≥32 字节随机串 |
| `AGENT_MODE` | `mock` | `mock` / `rule` / `llm` |
| `AGENT_BASE_URL` | 空 | `llm` 模式下的 Dify/兼容接口地址 |

种子账号：

- `demo / Demo@123`（USER，梁峻豪）
- `admin / Admin@123`（ADMIN）
- `wangjinsong / Demo@123`（USER，王劲松）

## 智能体三种模式

- `mock`：默认。读取 `backend/src/main/resources/agent-output.json`，用于联调/演示，固定产出四段纪要、4 个行动项、3 个追问。
- `rule`：本地规则抽取，无外部依赖。
- `llm`：调用 `AGENT_BASE_URL`，60 秒超时；失败时自动回退到 `rule`，仍不合法才返回 `AGENT_002`。

`llm` 模式下模型调用不占用数据库事务；只有校验通过后才在一个事务里写纪要、行动项、追问并置为 `READY`。

## API 文档

- Swagger UI：`http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON：`http://localhost:8080/v3/api-docs`
- 契约源文件：`api/openapi.yaml`（唯一事实来源，后端不改契约）

除 `POST /api/auth/login` 外，所有接口都需要 `Authorization: Bearer <token>`。错误统一为：

```json
{"code":"ACTION_001","message":"缺少负责人，无法确认","traceId":"...","details":[]}
```

## 冒烟验证

后端启动后，在仓库根目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1
```

脚本会新建一场会议并走完“创建 → 异步整理 → 四段纪要 → 行动项确认 → 导出 Markdown”主链路，不修改种子会议 101。

## 数据库

- 迁移：`backend/src/main/resources/db/migration/V1__schema.sql`、`V2__seed.sql`
- Flyway 在空库/已有库上自动执行；测试环境可设置 `DB_URL` 指向独立库。
- 表：`sys_user`、`meeting`、`meeting_member`、`transcript_segment`、`minutes_section`、`minutes_item`、`action_item`、`clarify_question`、`notification`、`agent_run`。

## 测试

```powershell
cd backend
mvn test
```

## 已知范围

- 登录、会议、异步整理、纪要、行动项、追问、导出、工作台、管理端统计均已实现。
- 重试接口与管理员用户列表已提供（P1 范围）。
- 未实现：退出登录、通知列表、手动新增行动项、独立运行日志查询。
- 前端仓库当前只有骨架页面，未在本次后端任务中改动。
