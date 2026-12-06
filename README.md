# 声动 · 议行 MeetingAction — 最终成品

这是 2026-12-06 的 Alpha 最终成品，包含可运行的前后端完整工程、OpenAPI 契约、数据库迁移、部署脚本和验收资料。

- 仓库：<https://github.com/Liangjunhao528/Software-engineering-2026>
- 版本：`v1.0.0-alpha.2`

![工作台](docs/evidence/real-backend/02-dashboard.png)

## 30 秒开始

详细步骤见 [启动说明.md](启动说明.md)。

```powershell
# 1. 建库（只需一次）
mysql -uroot -proot -e "CREATE DATABASE IF NOT EXISTS meetingaction DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

# 2. 后端（终端 A）
cd backend
mvn spring-boot:run

# 3. 前端（终端 B）
cd frontend
pnpm install --node-linker=hoisted --frozen-lockfile
pnpm dev
```

打开 `http://localhost:5173`，用 `demo / Demo@123` 登录；管理员 `admin / Admin@123`。

## 目录

```
Software-engineering-2026/   # 仓库根目录（alpha 项目文件）
├── 启动说明.md          # 完整启动、账号、排错
├── README.md
├── api/                 # OpenAPI 3.0.3 契约、示例、CHANGELOG
├── backend/             # Spring Boot 3.3.5 + MyBatis-Plus + Flyway + MySQL
├── frontend/            # Vue 3 + Vite + TypeScript + Pinia + Element Plus
├── ops/                 # 本地/容器化部署说明
├── scripts/smoke.ps1    # 14 步后端主链路冒烟
└── docs/                # 日志、联调记录、验收证据
```

## 主链路

登录 → 工作台 → 会议列表 → 新建会议 → 异步整理 → AI 自查 →（有缺口）待补全提醒 → 可回答/跳过/稍后继续 → 四段纪要（议题/结论/争议/待确认）→ 行动项确认/编辑/状态流转 → Markdown 导出。信息完整时整理后直接就绪，不弹追问。

## 已验证

- 后端 `mvn test` 通过（8 个单测），14 步 `smoke.ps1` 通过。
- 前端 `vue-tsc --noEmit`、`vite build` 通过。
- 真实后端浏览器验收通过：错误密码、demo 登录、工作台、列表、新建、整理、四段纪要、行动项、导出、admin 后台；无页面异常、无 5xx。截图在 `docs/evidence/real-backend/`。
- 补充验收：有信息缺口时会议进入“待补全”，追问抽屉自动打开，但可以通过遮罩、ESC、关闭按钮或“跳过”退出；可随时点“继续补全”重开；关闭最后一条追问后会议就绪；无缺口会议不弹窗。截图 `docs/evidence/real-backend/13-relaxed-drawer.png`、`14-relaxed-ready.png`。
- OpenAPI 3.0.3，`info.version 0.2.1`，20 个 operation；契约、示例和 CHANGELOG 在 `api/`。

## 已知范围

- 前端未做页面：失败任务重试、管理员用户列表（后端接口已提供）。
- 未实现：服务端退出登录、通知列表、手动新增行动项、独立运行日志、多租户。
- 标题搜索为前端分页过滤。
- Element Plus 全量引入，主包约 1.1 MB（gzip 378 KB）。

## 文档

- [启动说明.md](启动说明.md)：建库、后端、前端、账号、演示路径、排错。
- `api/openapi.yaml`：唯一契约；`api/CHANGELOG.md`：0.1.0 → 0.2.1。
- `docs/agent-prompt.md`：Agent 自查与追问提示词。
- `docs/evidence/`：冒烟记录、契约校验、真实后端截图。

## 团队

- 梁峻豪（3124004063）：后端、Agent、数据库、部署。
- 王劲松（3123004583）：前端、联调、测试、材料。

## 技术栈

Vue 3.5 / Vite 5.4 / TypeScript 5.6 / Pinia / Vue Router / Element Plus；Spring Boot 3.3.5 / Java 17 / MyBatis-Plus 3.5.7 / Flyway / MySQL 8+；JWT HS256；Dify/DeepSeek 兼容接口（`AGENT_MODE=llm`）。
