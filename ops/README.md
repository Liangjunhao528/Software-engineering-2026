# 部署说明

## 本地开发（推荐）

1. 本机 MySQL 8.0+ 建库 `meetingaction`。
2. `backend` 设置 `DB_USER` / `DB_PASSWORD` 后 `mvn spring-boot:run`。
3. 前端 `pnpm install && pnpm dev`，Vite 将 `/api` 代理到 `http://localhost:8080`。

## Docker Compose

```powershell
cd alpha/ops
docker compose up --build
```

包含 MySQL 8.0 与后端；MySQL 数据持久化在 `meetingaction-mysql` volume。首次启动由 Flyway 自动建表并写入种子数据。前端不在 Compose 内，按根目录 README 用 `pnpm dev` 启动；答辩演示以“本机 MySQL + 后端 + Vite”为准。

> 本次交付环境未安装 Docker，Compose 文件作为部署参考，未在本机实际拉起；本地验证以“本机 MySQL + `mvn spring-boot:run`”为准。

## 生产注意

- 替换 `JWT_SECRET` 为至少 32 字节随机值。
- 数据库密码不要使用默认 `root`。
- `AGENT_MODE=llm` 时设置 `AGENT_BASE_URL`，并确认外部模型服务可达。
- 反向代理需透传 `Authorization` 与 `X-Trace-Id`。
