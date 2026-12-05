# frontend 最小骨架

这是给王劲松的起步骨架，不是最终前端。它只验证：

- Vite + Vue 3 + TypeScript 能起；
- `/login` 能打开；
- axios 统一入口、token、401 处理有地方放。

## 跑起来

```powershell
cd frontend
pnpm install
pnpm dev
```

打开 `http://localhost:5173`，默认账号已填 `demo / Demo@123`。
后端没起时，登录会提示“服务未启动/网络异常”，这是正常的。

## 切 Mock

```powershell
npx @stoplight/prism-cli mock ..\api\openapi.yaml -p 4010
```

`.env.development`：

```
VITE_API_TARGET=http://localhost:4010
```

## 下一步

按 `../01-任务清单.md`：

1. F0：补 `layouts/AppLayout.vue`、`styles/`、页面路由。
2. F1：`pnpm gen:api` 生成类型；补 `utils/error.ts`。
3. F2—F10：逐页做，不要一次全开。

骨架里的 `LoginView` 是真实可改的登录壳；`HomeView` 只是占位，下一步换成工作台。
