# 登录接口契约（v1.1）

> 存放位置：`docs/design/api-contract.md`；与实现代码同仓、同 PR 版本管理。
> 变更历史：v1.0（2026-12-10，基线）→ v1.1（2026-12-13，CR-01 新增验证码字段）。

## 1. 端点

`POST /api/v1/auth/login`

请求头：`Content-Type: application/json`；生产环境必须经 HTTPS/TLS 1.2+。

## 2. 请求字段

| 字段 | 类型 | 必填 | 约束 | 说明 |
| --- | --- | --- | --- | --- |
| `username` | string | 是 | 去除首尾空格后 3–32 位 `[A-Za-z0-9_]` | 登录账号 |
| `password` | string | 是 | 8–64 位，不含空白 | 明文仅在 TLS 通道内传输，服务端不落库 |
| `rememberMe` | boolean | 否，默认 false | true=7 天令牌；false=30 分钟令牌 | “记住我” |
| `captchaId` | string | 是（v1.1） | 由 `POST /api/v1/auth/captcha` 签发 | 验证码挑战 ID |
| `captchaCode` | string | 是（v1.1） | 4 位字母数字，忽略大小写 | 用户输入答案，一次有效 |

示例：

```json
{
  "username": "admin",
  "password": "Admin@2026",
  "rememberMe": false,
  "captchaId": "5b1e2e40-9d0e-4d7d-b0a4-1e28a02aaf7c",
  "captchaCode": "K7M2"
}
```

## 3. 响应字段

| 字段 | 类型 | 必有 | 说明 |
| --- | --- | --- | --- |
| `status` | enum | 是 | `SUCCESS` / `VALIDATION_ERROR` / `CAPTCHA_INVALID` / `BAD_CREDENTIALS` / `ACCOUNT_LOCKED` / `ACCOUNT_INACTIVE` |
| `message` | string | 是 | 可直接展示的中文消息 |
| `token` | string \| null | 是 | 仅 `SUCCESS` 非空；32 字节随机数的 Base64URL 编码（43 字符） |
| `tokenExpiresAt` | ISO-8601 instant \| null | 是 | 仅成功时返回；30 分钟或 7 天后 |
| `remainingAttempts` | int \| null | 是 | 口令错误后的剩余可尝试次数；仅 1–4 次失败返回 |
| `lockRemainingSeconds` | long \| null | 是 | 仅 `ACCOUNT_LOCKED` 返回；起始 900，按秒递减 |

成功示例：

```json
{
  "status": "SUCCESS",
  "message": "登录成功",
  "token": "Xh2...43chars",
  "tokenExpiresAt": "2026-12-12T08:30:00Z",
  "remainingAttempts": null,
  "lockRemainingSeconds": null
}
```

错误示例（第 5 次口令错误）：

```json
{
  "status": "ACCOUNT_LOCKED",
  "message": "账号已锁定，请 15 分钟后再试",
  "token": null,
  "tokenExpiresAt": null,
  "remainingAttempts": null,
  "lockRemainingSeconds": 900
}
```

## 4. 验证码签发契约

`POST /api/v1/auth/captcha` → `201 Created`

```json
{
  "captchaId": "5b1e2e40-9d0e-4d7d-b0a4-1e28a02aaf7c",
  "imageUrl": "/api/v1/auth/captcha/5b1e2e40-9d0e-4d7d-b0a4-1e28a02aaf7c.png",
  "expiresAt": "2026-12-12T08:05:00Z"
}
```

服务端只在签发时保留答案；图片由同一挑战渲染。验证无论成功或失败都会消费该挑战，重放返回 `CAPTCHA_INVALID`。

## 5. 错误码与 HTTP 状态映射（控制器层约定）

| 业务状态 | HTTP | 说明 |
| --- | --- | --- |
| SUCCESS | 200 | 登录成功 |
| VALIDATION_ERROR | 400 | 字段校验失败，message 指明字段 |
| CAPTCHA_INVALID | 400 | 验证码缺失/错误/过期/重放 |
| BAD_CREDENTIALS | 401 | 口令错误或账号不存在，使用同一消息 |
| ACCOUNT_LOCKED | 423 | 账户锁定，返回剩余秒数 |
| ACCOUNT_INACTIVE | 403 | 账号未激活 |

## 6. 兼容性

v1.1 对 v1.0 为破坏式请求变更（新增必填验证码字段），已通过 CR-01 评审；所有原有调用方与测试同步改造，未保留旧的无验证码入口。
