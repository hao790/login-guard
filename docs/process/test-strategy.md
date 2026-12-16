# 测试策略、用例与追溯

## 1. 分层策略

- **单元测试 / 验收测试（Verification，JUnit 5 + Maven Surefire）**：直接测试 `LoginService` 与安全组件。使用 `@ParameterizedTest` 覆盖输入边界与失败次数边界；`Clock` 注入控制 TTL 与锁定到期；JaCoCo 量化行/分支覆盖。
- **系统测试（Validation，PingCode 测试执行）**：按 TC-01～TC-20 在测试计划中执行并记录实际结果，缺陷进入缺陷池并完成生命周期闭环。
- **测试左移**：REV-01 评审通过后，在写实现前即由 AC 推导 TC-01～TC-15；CR-01 影响分析时同步新增 TC-16～TC-19。测试用例与需求基线同版本管理。
- **方法**：等价类划分（账号、口令、验证码）、边界值分析（3/32、8/64、4/5 次、14:59/15:00、4:59/5:00、29:59/30:00、6d23:59/7d）、状态转换（正常→锁定→到期）、错误推测（账号枚举、验证码重放、验证码失败计入锁定）。

## 2. 等价类与边界分析

**账号**：有效等价类为已注册且激活、3–32 位 `[A-Za-z0-9_]`；无效等价类为空/仅空格、长度 <3、>32、含非法字符、中文、带首尾空格（裁剪后有效）。边界取 2/3/32/33。

**口令**：有效为与账号匹配、8–64 位、不含空白；无效为错误口令、空/仅空格、7 位、65 位、含空白、账号不存在。边界取 7/8/64/65。PBKDF2 哈希本身不可逆，验证由 `matches` 完成。

**连续错误次数**：0/1/2/3 次不锁；4 次是“锁前最后一个安全点”（remainingAttempts=1）；5 次恰达阈值立即锁定 900 秒；锁定期内任意次数/正确口令均拒绝；15:00 到点解锁。BUG-01 即 4/5 边界缺陷。

**验证码**：有效为服务端签发、4 位、5 分钟内首次提交且答案（忽略大小写）正确；无效为缺失、空白、错误、未知 ID、重放、过期（恰 5:00）；4:59 为有效边界。

**令牌**：普通会话 30 分钟；记住我 7 天；29:59/30:00 与 6d23:59/7d 为边界。

## 3. 覆盖标准

1. 每条 FR 至少被 1 条验收用例覆盖；本基线 4/4 FR 均有覆盖，需求覆盖率 100%。
2. 每条 AC 至少被 1 条断言覆盖；边界值（4/5、14:59/15:00、4:59/5:00、29:59/30:00）必须落在测试数据中。
3. `LoginService` 行覆盖 ≥ 90%；实际 100%（61/61），分支 92.3%（48/52）；整体行覆盖 97.9%（187/191）。
4. 所有 P0/高优先级需求用例 100% 通过；BUG-01 关闭且回归通过。

## 4. 测试用例表

| 用例编号 | 覆盖需求 | 设计方法 | 前置条件 | 测试步骤 | 输入数据 | 预期结果 | 实际结果 | 通过/失败 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TC-01 | FR-01/AC1.1 | 有效等价类 | admin 已注册且激活 | 申请验证码；输入正确账号口令和验证码，提交登录 | admin / Admin@2026 / 有效验证码 | SUCCESS，返回 token，过期时间=当前+30min | 与预期一致 | 通过 |
| TC-02 | FR-01/AC1.2 | 无效等价类 | admin 存在且未锁定 | 输入错误口令与有效验证码 | admin / Wrong@2026 | BAD_CREDENTIALS，“账号或密码错误”，token=null，remainingAttempts=4 | 与预期一致 | 通过 |
| TC-03 | FR-01/AC1.2 | 无效等价类 | 账号 ghost 不存在 | 输入格式合法的未注册账号 | ghost / Ghost@2026 | 与 TC-02 相同的状态与消息，remainingAttempts=null，不泄露账号是否存在 | 与预期一致 | 通过 |
| TC-04 | FR-01/AC1.3 | 边界值（空） | 无 | 账号留空提交 | 空账号 / Admin@2026 | VALIDATION_ERROR，“请输入账号”，不查库、不计数 | 与预期一致 | 通过 |
| TC-05 | FR-01/AC1.3 | 边界值/等价类 | 存在 3 位与 32 位账号 | 依次提交 2/33 位、非法字符、中文、3 位、32 位账号 | ab、33×u、bad!name、中文账号、abc、32×u | 前 4 组 VALIDATION_ERROR；3 位与 32 位账号（正确口令）SUCCESS | 与预期一致（6 组参数） | 通过 |
| TC-06 | FR-01/AC1.3 | 边界值 | 存在 8 位与 64 位口令账户 | 提交 8/7/64/65 位及含空白口令 | pwd8/Abcd1234、Abcd123、pwd64/64 位、65 位、Abcd 1234 | 8 与 64 位 SUCCESS；7/65 位“密码长度需为 8–64 位”；含空白“密码不能包含空白字符” | 与预期一致（5 组参数） | 通过 |
| TC-07 | FR-01/AC1.3 | 边界值 | admin 存在 | 分别提交空串、全空格口令 | admin / ""、admin / "   " | 均为 VALIDATION_ERROR，“请输入密码”，不增加失败次数 | 与预期一致 | 通过 |
| TC-08 | FR-01/AC1.4 | 状态转换 | pending 存在但未激活 | 输入正确口令与有效验证码 | pending / Pending@2026 | ACCOUNT_INACTIVE，“账号未激活，请先激活”，token=null | 与预期一致 | 通过 |
| TC-09 | FR-02/AC2.1 | 边界值（1–4 次） | admin 初始 failedAttempts=0 | 循环 n=1..4：每次申请新验证码并输错口令 | admin / Wrong@2026，n=1,2,3,4 | 每次 BAD_CREDENTIALS，remainingAttempts=5−n；不锁定，lockedUntil=null | 与预期一致（4 组参数） | 通过 |
| TC-10 | FR-02/AC2.2 | 边界值（恰达阈值） | 已连续失败 4 次 | 第 5 次申请新验证码并输错口令 | admin / Wrong@2026 | ACCOUNT_LOCKED，message“账号已锁定，请 15 分钟后再试”，lockRemainingSeconds=900，lockedUntil=now+15min | 与预期一致 | 通过 |
| TC-11 | FR-02/AC2.3 | 状态转换 | admin 已被锁定，时间推进 1 分钟 | 申请有效验证码并提交正确口令 | admin / Admin@2026 | 仍 ACCOUNT_LOCKED，lockRemainingSeconds=840，message 含“14 分钟”，token=null | 与预期一致 | 通过 |
| TC-12 | FR-02/AC2.4 | 边界值（14:59/15:00） | admin 已锁定 | 推进 14:59 尝试正确登录；再推进 1 秒后尝试正确登录 | admin / Admin@2026 | 前者 ACCOUNT_LOCKED、剩余 1 秒；后者 SUCCESS，failedAttempts=0，lockedUntil=null | 与预期一致 | 通过 |
| TC-13 | FR-02/AC2.5 | 状态转换 | 连续失败 3 次 | 正确登录成功后，再输错一次 | admin / Admin@2026；随后 Wrong@2026 | 成功时计数清零；后续错误从 remainingAttempts=4 重新开始、failedAttempts=1 | 与预期一致 | 通过 |
| TC-14 | FR-03/AC3.1 | 边界值 | 系统时间 T0；rememberMe=false | 登录；推进至 T0+29:59 与 T0+30:00 解析令牌 | admin / Admin@2026，rememberMe=false | expiresAt=T0+30min；29:59 有效；30:00 失效 | 与预期一致 | 通过 |
| TC-15 | FR-03/AC3.2 | 边界值 | 系统时间 T0；rememberMe=true | 登录；推进至 T0+6d23:59 与 T0+7d 解析令牌 | admin / Admin@2026，rememberMe=true | expiresAt=T0+7d；6d23:59 有效；7d 失效 | 与预期一致 | 通过 |
| TC-16 | FR-04/AC4.1 | 错误推测/边界 | admin 存在 | 不传验证码；再以已签发挑战但空白答案提交 | 无 captcha 字段；captchaCode="   " | 均 CAPTCHA_INVALID，“请输入验证码”，token=null，failedAttempts=0 | 与预期一致 | 通过 |
| TC-17 | FR-04/AC4.2 | 错误推测 | admin 存在 | 分别提交错误答案（新挑战）与未知 ID 的验证码，再用有效验证码成功登录 | 错误答案 ZZZZ；ID no-such-id；最终有效挑战 | 前两次 CAPTCHA_INVALID，“验证码错误或已过期”；failedAttempts=0、未锁定；最终 SUCCESS | 与预期一致 | 通过 |
| TC-18 | FR-04/AC4.4 | 状态转换 | 已签发挑战 C | 用 C 成功登录一次；再用同一 C 重放 | 同一 captchaId+captchaCode 两次 | 首次 SUCCESS；重放 CAPTCHA_INVALID，token=null | 与预期一致 | 通过 |
| TC-19 | FR-04/AC4.3 | 边界值（4:59/5:00） | 分别在 T0 与 T0 签发挑战 | 推进 4:59 提交；另一挑战推进 5:00 提交 | admin / Admin@2026，有效/已过期挑战 | 4:59 SUCCESS；5:00 CAPTCHA_INVALID，“验证码错误或已过期” | 与预期一致 | 通过 |
| TC-20 | NFR-SEC-01 | 安全性检查/等价类 | 5 个已注册账户（含密码边界） | 检查仓储中 passwordHash；验证正/负口令匹配 | admin、alice、pending、pwd8、pwd64 | 均以 `pbkdf2_sha256$120000$` 开头，非明文、不含明文片段；正确口令匹配、追加字符不匹配；不同用户哈希不同 | 与预期一致 | 通过 |

> 说明：`TC-09`、`TC-05`、`TC-06` 为参数化测试，JUnit 分别展开为 4、6、5 次执行；加上其余场景，TC-01～TC-20 共 32 项执行，全部通过。另有 24 项组件/防御性单元测试（详见 Surefire 报告），合计 56 项。

## 5. JUnit ↔ AC 映射（关键代表）

```java
@ParameterizedTest(name = "TC-09 连续错误 {0} 次 → 不锁定且返回剩余次数")
@ValueSource(ints = {1, 2, 3, 4})
void tc09_belowThreshold_doesNotLock(int attempts) { /* ... */ }

@Test
@DisplayName("TC-10 第 5 次连续失败 → 恰好达到阈值并锁定 15 分钟")
void tc10_fifthFailure_locksExactlyFifteenMinutes() {
    f.failTimes("admin", 4);
    LoginResult fifth = f.wrongPassword("admin");
    assertEquals(LoginStatus.ACCOUNT_LOCKED, fifth.status());
    assertEquals(900L, fifth.lockRemainingSeconds());
}

@Test
@DisplayName("TC-20 口令安全存储 → PBKDF2 加盐哈希，非明文且不含明文片段")
void tc20_passwordsStoredAsSaltedPbkdf2Hashes() { /* ... */ }
```

完整 56 项测试位于 `src/test/java`。JaCoCo 报告路径：`target/site/jacoco/index.html`。

## 6. 缺陷追溯

BUG-01（高，TC-10）：“应锁定 / 实际第 6 次才锁”——缺陷版本上全量 56 项中 3 项失败（TC-10、TC-11、TC-12）。状态：新建→修复中→待验证→已关闭；修复提交 `b682821 fix(auth): lock account on fifth failure (BUG-01)`，回归 TC-09～TC-12 与全量 56 项通过。详情见 `defect-BUG-01.md`。

## 7. 需求—用例—代码追溯矩阵

| 需求编号 | 设计文档章节 | 实现位置（类/方法） | 覆盖用例 | 测试结果 |
| --- | --- | --- | --- | --- |
| FR-01 | api-contract §2/§3；sequence-diagram §1 | `LoginService.login()`、`validateInput()`；`PasswordEncoder.matches()` | TC-01～TC-08、TC-20 | 全部通过（含 BUG-01 无关回归） |
| FR-02 | sequence-diagram §2 状态机；security-design §3 | `LoginService.recordFailure()`、`isLocked()`、`lockedResult()` | TC-09～TC-13 | 通过（BUG-01 修复后） |
| FR-03 | api-contract §3；security-design §4 | `LoginService.login()` 中 TTL 选择；`InMemoryTokenStore.issue()/resolve()` | TC-01、TC-14、TC-15 | 全部通过 |
| FR-04 | api-contract §2/§4；security-design §2 | `LoginService.validateInput()`；`InMemoryCaptchaService.issue()/verify()` | TC-16～TC-19 | 全部通过（CR-01 新增） |
| NFR-SEC-01 | security-design §1 | `PasswordEncoder.encode()/matches()`；`UserAccount.passwordHash` | TC-20、UT-PWD-01～04 | 全部通过 |
| NFR-PERF-01 | security-design §4；metrics-pdca | `LoginService.login()` 全链路 | 性能探针（200 次，非 TC） | 平均 19.42 ms，P95 20.29 ms，达标 |
