# 核心时序与状态设计

## 1. 登录成功主流程（v1.1）

```mermaid
sequenceDiagram
    actor U as 已注册用户
    participant P as 登录页/控制器
    participant C as CaptchaService
    participant L as LoginService
    participant R as UserRepository
    participant E as PasswordEncoder
    participant T as TokenStore

    U->>P: 进入登录页
    P->>C: issue()
    C-->>P: captchaId + 4 位答案（TTL 5 分钟）
    U->>P: username, password, captchaId, captchaCode, rememberMe
    P->>L: login(LoginRequest)
    L->>L: validateInput() 账号/口令/验证码非空与格式
    L->>C: verify(captchaId, captchaCode)
    C-->>L: true（挑战已消费）
    L->>R: findByUsername(username)
    R-->>L: UserAccount
    L->>L: isLocked(now)
    L->>E: matches(password, passwordHash)
    E-->>L: true（PBKDF2 常量时间比较）
    L->>L: 检查 active；resetFailures()
    L->>T: issue(userId, rememberMe ? 7d : 30m)
    T-->>L: token
    L-->>P: LoginResult(SUCCESS, token, tokenExpiresAt)
    P-->>U: 跳转首页，Cookie/存储令牌
```

## 2. 失败计数与锁定状态机

```mermaid
stateDiagram-v2
    [*] --> 正常: 账户创建 / 成功登录或到期后清零
    正常 --> 正常: 验证码错误（不计数）
    正常 --> 正常: 口令错误，failedAttempts < 5（返回剩余次数）
    正常 --> 锁定: 第 5 次口令错误，lockedUntil=now+15min
    锁定 --> 锁定: 锁定期内任何登录，返回剩余时间
    锁定 --> 正常: now >= lockedUntil，计数清零
    正常 --> 已登录: 口令正确且 active
    已登录 --> [*]: 令牌 30min / 7d 到期
```

关键不变量：

1. 失败次数只在“口令错误”时递增；验证码错误、字段校验错误不计数。
2. 锁定期检查先于口令比较，锁定期内即使口令正确也拒绝。
3. 边界比较：`attempts >= 5`（第 5 次锁定，不是第 6 次——BUG-01 修复点）；`now.isBefore(lockedUntil)` 为锁定，等于到期时刻即解锁。
4. 令牌只由服务端保存并校验；客户端不可伪造用户 ID。

## 3. 设计文档索引

| 文档 | 内容 | 对应实现 |
| --- | --- | --- |
| `api-contract.md` | `POST /api/v1/auth/login`、验证码签发、状态码 | `LoginRequest` / `LoginResult` / `LoginStatus` |
| `sequence-diagram.md` | 成功主流程、锁定状态机 | `LoginService.login()`、`isLocked()` |
| `security-design.md` | PBKDF2、验证码、令牌、账户枚举防护 | `PasswordEncoder`、`InMemoryCaptchaService`、`InMemoryTokenStore` |
