# LoginGuard：用户登录验证模块

> 软件过程综合项目实践（2024 级软件工程 · 软件过程）
> 学生：周志豪（202421091015） · 指导教师：彭川

LoginGuard 是一个以“过程可追溯”为第一目标的登录验证模块。项目把三层需求、用例规约、基线、变更请求、设计资产、Pull Request、测试用例与缺陷记录放在同一条证据链上：**每条需求都有验收标准，每条测试用例都追溯到需求，每个缺陷都关联修复提交**。

## 1. 版本与范围

| 基线 | 日期 | 范围 |
| --- | --- | --- |
| v1.0 | 2026-12-10 | FR-01 账号密码校验、FR-02 失败计数与锁定、FR-03 记住登录状态 |
| v1.1 | 2026-12-13 | CR-01：新增 FR-04 图形验证码，登录请求增加 `captchaId` / `captchaCode` |

不在本期范围：用户注册、找回密码、短信/第三方登录。需求池中保留为后续迭代候选。

## 2. 快速验证

环境：JDK 21、Maven 3.9+（JDK 25 下 JaCoCo 0.8.12 暂不兼容；本实验用 JDK 21 运行覆盖率）。

```bash
mvn clean test
```

- JUnit 5：**56** 个测试执行，**56 / 56** 通过（其中 TC 场景经参数化展开为 32 项，组件/防御性单测 24 项）。
- JaCoCo：整体行覆盖 **97.9%**（187 / 191），分支覆盖 **92.9%**（91 / 98）；`LoginService` 行覆盖 **100%**（61 / 61）。
- 性能探针（预热 30 次后 200 次登录）：平均 19.42 ms，P95 20.29 ms，最大 23.31 ms（NFR：P95 ≤ 500 ms）。

> 项目位于含中文目录时，Windows 下 Surefire 的引导 JAR 可能出现路径编码问题；将 `pom.xml` 与 `src/` 放到纯英文路径运行即可复现覆盖率报告。这属于本地工具链约束，不是业务代码问题。

## 3. 关键业务规则

| 规则 | 取值 | 追溯 |
| --- | --- | --- |
| 账号格式 | 3–32 位字母、数字或下划线 | FR-01 / AC1.3 |
| 口令格式 | 8–64 位，不含空白字符 | FR-01 / AC1.3 |
| 口令存储 | PBKDF2-HMAC-SHA256，16 字节随机盐，120,000 次迭代，常量时间比较 | NFR-SEC-01 |
| 失败锁定 | 同一账户连续失败 **5 次**立即锁定 **15 分钟**；锁定期内正确口令也拒绝；到期或成功后计数清零 | FR-02 / AC2.1–AC2.5 |
| 图形验证码 | 4 位，5 分钟有效、一次消费、忽略大小写；验证码错误不计入口令失败次数 | FR-04 / AC4.1–AC4.4（CR-01） |
| 令牌 | 32 字节随机数，Base64URL 编码；未勾选“记住我” 30 分钟，勾选后 7 天 | FR-03 / AC3.1–AC3.3 |

## 4. 目录结构

```text
login-guard/
├─ src/main/java/com/scmu/loginguard/
│  ├─ domain/        LoginRequest、LoginResult、LoginStatus、UserAccount
│  ├─ repository/    UserRepository 与内存实现
│  ├─ security/      PasswordEncoder、CaptchaService、TokenStore
│  └─ service/       LoginService（用例编排与锁定状态机）
├─ src/test/java/    可追溯验收测试、组件单测与性能探针
├─ docs/
│  ├─ requirements/  三层需求、AC、用例规约、变更记录
│  ├─ design/        接口契约、时序图、状态机、安全设计
│  └─ process/       评审、测试策略、BUG-01、度量与 PDCA
├─ .github/workflows/ci.yml
└─ pom.xml
```

## 5. 过程追溯

- 需求 → 用例：`docs/process/test-strategy.md` 的测试用例表（TC-01～TC-20）。
- 用例 → 代码：JUnit 方法用 `@DisplayName("TC-xx ...")` 标注；关键断言对应 AC。
- 缺陷：`docs/process/defect-BUG-01.md`，修复提交 `fix(auth): lock account on fifth failure (BUG-01)`。
- 变更：`docs/process/change-request-CR-01.md`，对应 `feature/captcha` 分支与 PR。
- 度量与复盘：`docs/process/metrics-pdca.md`。

## 6. 提交规范

采用 Conventional Commits：`feat(auth)`、`fix(auth)`、`test(auth)`、`docs(design)`、`ci(build)`。每个功能 PR 在描述中使用 `Closes #<issue>` 关联需求卡片，并引用基线版本 / 变更单号。
