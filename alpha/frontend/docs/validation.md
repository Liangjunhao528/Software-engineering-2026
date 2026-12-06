# 前端验收说明

> 历史说明：本文件记录的是 Mock 阶段的页面验收（桌面 1366×768、手机 390×844），不代表真实后端联调。真实后端验收见 `docs/implementation-notes.md` 与根目录 `docs/evidence/real-backend/`（01—14）。

本次验收使用本地模拟数据。截图是实际 Chrome 页面，不是设计图。

- 桌面 1366×768、手机 390×844。
- `tests/browser.cjs`：登录成功/失败、刷新保持、列表搜索/空态、新建校验/跳转、整理与刷新恢复、纪要引用、501/502 确认规则、追问回答、Markdown 下载、权限、退出、管理员统计、响应式及控制台/资源检查。
- `tests/edge-cases.cjs`：编辑负责人、并发重复确认、开始/完成、批量失败、跳过追问、取消、分页状态搜索、FAILED、三次查询失败、401 过期。
- 并发/失败测试通过修改临时浏览器内模拟状态制造条件，不写后端或数据库。
- 结果详见 `evidence/browser-results.json`、`evidence/edge-results.json`。
- 桌面截图 `01-login.png` 至 `10-admin.png`；手机截图 `mobile-*.png`。
- 两个脚本通过退出码 0 表示成功，失败会退出 1，并记录失败原因。
