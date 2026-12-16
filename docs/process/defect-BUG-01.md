# 缺陷记录 BUG-01：账户锁定边界偏移一位

| 字段 | 内容 |
| --- | --- |
| 缺陷 ID | BUG-01 |
| 标题 | 连续输错 5 次未锁定，第 6 次才锁定 |
| 关联用例 | TC-09（4 次不锁）、TC-10（第 5 次应锁定） |
| 关联需求 | FR-02 / AC2.2 |
| 严重级别 | 高（核心安全验收不通过） |
| 发现环境 | 本地 JUnit 5 + JDK 21，`mvn test` |
| 状态流转 | 新建（12-11）→ 修复中（12-11）→ 待验证（12-11）→ 已关闭（12-12） |
| 关联修复提交 | `b682821 fix(auth): lock account on fifth failure (BUG-01)` |
| 回归结果 | 全量 56/56 通过；TC-09/10 通过 |

## 重现步骤

1. 使用存在且激活的账号 `admin`，连续 4 次输入错误口令（每次使用新的有效验证码）。
2. 第 5 次继续输入错误口令。
3. 观察响应状态与 `lockRemainingSeconds`。

## 预期 / 实际

- 预期：第 5 次错误立即返回 `ACCOUNT_LOCKED`，`lockRemainingSeconds=900`，`failedAttempts=5`。
- 实际：第 5 次仍返回 `BAD_CREDENTIALS`（`remainingAttempts=0`），第 6 次才锁定 —— 边界判断写成了 `attempts > MAX_FAILED_ATTEMPTS`，产生 off-by-one。缺陷版本上执行全量 JUnit：56 项中 3 项失败（TC-10 期望 ACCOUNT_LOCKED 实际 BAD_CREDENTIALS；TC-11、TC-12 因未锁定而意外成功），另外 53 项通过。

## 根因分析

`LoginService.recordFailure()` 在递增失败次数后使用了严格大于比较；而等价类边界设计要求“恰达阈值即锁定”。评审 REV-02 中曾指出的 D-02 风险未被首版测试覆盖：早期测试只覆盖 3 次失败和 6 次失败，没有断言第 5 次的精确行为。

## 修复

```java
// before（缺陷）
if (attempts > MAX_FAILED_ATTEMPTS) { ... }
// after（修复）
if (attempts >= MAX_FAILED_ATTEMPTS) { ... }
```

修复提交同时加入 `tc10_fifthFailure_locksExactlyFifteenMinutes` 与 `tc09_belowThreshold_doesNotLock` 参数化断言（1–4 次不锁，剩余次数 4–1；第 5 次锁 15 分钟）。评审发现记录保留在缺陷评论中，修复提交信息带 `(BUG-01)`。

## 验证与关闭

修复后执行 `mvn clean test`：56 个测试全部通过（含 TC-09/TC-10/TC-11/TC-12）。回归锁定到期边界和成功后计数清零无回归。2026-12-12 由发现人复核关闭。
