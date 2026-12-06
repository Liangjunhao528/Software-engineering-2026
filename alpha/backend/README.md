# backend

Spring Boot 3.3.5 / Java 17 后端，按 `../api/openapi.yaml` 契约实现。

## 技术栈

- Spring Boot Web + Validation
- MyBatis-Plus 3.5.7
- MySQL Connector/J 9.7.0
- Flyway 13.13.0（core + mysql）
- springdoc-openapi 2.6.0
- jjwt 0.12.6
- BCrypt（spring-security-crypto）

## 本地运行

```powershell
$env:DB_USER="root"
$env:DB_PASSWORD="你的密码"
mvn spring-boot:run
```

Flyway 在启动时自动执行 `src/main/resources/db/migration` 下的迁移。数据库为空时会自动建表并写入种子数据。

## 包结构

```
com.shengdong.meetingaction
├── common      # 错误码、统一异常、TraceId、分页
├── config      # MyBatis-Plus、Flyway、JWT、Agent、CORS、异步线程池
├── security    # JWT 签发/校验、登录拦截器、当前用户上下文
├── auth        # 登录、当前用户
├── meeting     # 会议 CRUD、列表、详情
├── agent       # 异步整理、mock/rule/llm 客户端、校验、进度
├── minutes     # 四段纪要、原始转写
├── action      # 行动项查询/更新/确认/批量确认
├── question    # 追问回答/跳过
├── export      # Markdown 导出
├── dashboard   # 工作台
└── admin       # 管理端统计与用户列表
```

## 关键约束

- 行动项确认使用条件更新 `WHERE id=? AND status='PENDING'`，重复确认返回 `409 ACTION_003`。
- 确认行动项与写入通知在同一事务。
- Agent 调用与结果校验在事务外，校验通过后才落库。
- 所有错误返回 `{code,message,traceId,details}`，`X-Trace-Id` 会回写响应头。

## 测试

```powershell
mvn test
```

当前 8 个测试，覆盖 JWT 签发/篡改、种子 BCrypt 密码、Agent 结果校验与自动追问生成、补全闸门（无 OPEN 即 READY / 有 OPEN 保持 CLARIFYING）。
