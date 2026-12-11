package com.scmu.loginguard.service;

import com.scmu.loginguard.domain.LoginRequest;
import com.scmu.loginguard.domain.LoginResult;
import com.scmu.loginguard.domain.LoginStatus;
import com.scmu.loginguard.security.CaptchaChallenge;
import com.scmu.loginguard.support.AuthFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Optional;
import java.util.stream.Stream;

import static com.scmu.loginguard.support.AuthFixture.ADMIN_PASSWORD;
import static com.scmu.loginguard.support.AuthFixture.PWD64;
import static com.scmu.loginguard.support.AuthFixture.PWD8;
import static com.scmu.loginguard.support.AuthFixture.USERNAME_32;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 可追溯验收测试：方法上的 TC-xx 与实验报告 5.3 测试用例表一一对应。
 * 需求基线 v1.1 = FR-01 账号密码校验、FR-02 失败计数与锁定、FR-03 记住登录、FR-04 图形验证码。
 */
class LoginServiceTest {
    private AuthFixture f;

    @BeforeEach
    void setUp() {
        f = new AuthFixture();
    }

    @Test
    @DisplayName("TC-01 有效账号密码 + 有效验证码 → 登录成功并签发令牌")
    void tc01_validCredentials_loginSucceeds() {
        CaptchaChallenge captcha = f.issue();
        LoginResult result = f.login("admin", ADMIN_PASSWORD, captcha);

        assertEquals(LoginStatus.SUCCESS, result.status());
        assertEquals("登录成功", result.message());
        assertNotNull(result.token());
        assertFalse(result.token().isBlank());
        assertEquals(AuthFixture.BASE.plus(LoginService.SESSION_TTL), result.tokenExpiresAt());
        assertNull(result.remainingAttempts());
        assertNull(result.lockRemainingSeconds());
        assertEquals(Optional.of("u-admin"), f.tokens.resolve(result.token()));
        assertEquals(0, f.admin.getFailedAttempts());
    }

    @Test
    @DisplayName("TC-02 有效格式但密码错误 → 统一凭证错误提示、不发令牌并记录一次失败")
    void tc02_wrongPassword_genericErrorAndCounted() {
        LoginResult result = f.login("admin", "Wrong@2026");

        assertEquals(LoginStatus.BAD_CREDENTIALS, result.status());
        assertEquals("账号或密码错误", result.message());
        assertNull(result.token());
        assertEquals(4, result.remainingAttempts());
        assertEquals(1, f.admin.getFailedAttempts());
        assertNull(f.admin.getLockedUntil());
    }

    @Test
    @DisplayName("TC-03 账号不存在 → 与密码错误相同的提示，不泄露账号是否存在")
    void tc03_unknownAccount_sameGenericMessage() {
        LoginResult result = f.login("ghost", "Ghost@2026");

        assertEquals(LoginStatus.BAD_CREDENTIALS, result.status());
        assertEquals("账号或密码错误", result.message());
        assertNull(result.token());
        assertNull(result.remainingAttempts());
        assertNull(f.admin.getLockedUntil());
    }

    @Test
    @DisplayName("TC-04 账号为空 → 前置校验拦截并提示“请输入账号”")
    void tc04_emptyUsername_rejected() {
        LoginResult result = f.login("", ADMIN_PASSWORD);

        assertEquals(LoginStatus.VALIDATION_ERROR, result.status());
        assertEquals("请输入账号", result.message());
        assertNull(result.token());
        assertEquals(0, f.admin.getFailedAttempts());
    }

    @ParameterizedTest(name = "TC-05 账号长度/格式边界[{0}] → {1}")
    @MethodSource("usernameBoundaries")
    void tc05_usernameBoundaries(String username, String password, LoginStatus expected, String expectedMessage) {
        LoginResult result = f.login(username, password);

        assertEquals(expected, result.status());
        if (expectedMessage == null) {
            assertTrue(result.isSuccess());
            assertNotNull(result.token());
        } else {
            assertEquals(expectedMessage, result.message());
            assertNull(result.token());
        }
    }

    static Stream<Arguments> usernameBoundaries() {
        String tooLong = "u".repeat(33);
        return Stream.of(
                Arguments.of("ab", ADMIN_PASSWORD, LoginStatus.VALIDATION_ERROR, "账号格式不正确（3–32 位字母、数字或下划线）"),
                Arguments.of(tooLong, ADMIN_PASSWORD, LoginStatus.VALIDATION_ERROR, "账号格式不正确（3–32 位字母、数字或下划线）"),
                Arguments.of("bad!name", ADMIN_PASSWORD, LoginStatus.VALIDATION_ERROR, "账号格式不正确（3–32 位字母、数字或下划线）"),
                Arguments.of("中文账号", ADMIN_PASSWORD, LoginStatus.VALIDATION_ERROR, "账号格式不正确（3–32 位字母、数字或下划线）"),
                Arguments.of("abc", "Abc@12345", LoginStatus.SUCCESS, null),
                Arguments.of(USERNAME_32, "UserId@2026", LoginStatus.SUCCESS, null));
    }

    @ParameterizedTest(name = "TC-06 密码长度/空白边界[{1}] → {2}")
    @MethodSource("passwordBoundaries")
    void tc06_passwordBoundaries(String username, String password, LoginStatus expected, String expectedMessage) {
        LoginResult result = f.login(username, password);

        assertEquals(expected, result.status());
        if (expectedMessage == null) {
            assertTrue(result.isSuccess());
        } else {
            assertEquals(expectedMessage, result.message());
            assertNull(result.token());
        }
    }

    static Stream<Arguments> passwordBoundaries() {
        return Stream.of(
                Arguments.of("pwd8", PWD8, LoginStatus.SUCCESS, null),
                Arguments.of("pwd8", "Abcd123", LoginStatus.VALIDATION_ERROR, "密码长度需为 8–64 位"),
                Arguments.of("pwd64", PWD64, LoginStatus.SUCCESS, null),
                Arguments.of("pwd64", PWD64 + "c", LoginStatus.VALIDATION_ERROR, "密码长度需为 8–64 位"),
                Arguments.of("pwd8", "Abcd 1234", LoginStatus.VALIDATION_ERROR, "密码不能包含空白字符"));
    }

    @Test
    @DisplayName("TC-07 密码为空或全空格 → 提示“请输入密码”")
    void tc07_blankPassword_rejected() {
        LoginResult empty = f.login("admin", "");
        LoginResult spaces = f.login("admin", "   ");

        assertEquals(LoginStatus.VALIDATION_ERROR, empty.status());
        assertEquals("请输入密码", empty.message());
        assertEquals(LoginStatus.VALIDATION_ERROR, spaces.status());
        assertEquals("请输入密码", spaces.message());
        assertEquals(0, f.admin.getFailedAttempts());
    }

    @Test
    @DisplayName("TC-08 账号未激活且口令正确 → 拒绝登录并提示先激活")
    void tc08_inactiveAccount_rejected() {
        LoginResult result = f.login("pending", "Pending@2026");

        assertEquals(LoginStatus.ACCOUNT_INACTIVE, result.status());
        assertEquals("账号未激活，请先激活", result.message());
        assertNull(result.token());
        assertEquals(0, f.pending.getFailedAttempts());
    }

    @ParameterizedTest(name = "TC-09 连续错误 {0} 次 → 不锁定且返回剩余次数")
    @ValueSource(ints = {1, 2, 3, 4})
    void tc09_belowThreshold_doesNotLock(int attempts) {
        LoginResult last = null;
        for (int i = 1; i <= attempts; i++) {
            last = f.wrongPassword("admin");
            assertNotNull(last);
            assertEquals(LoginStatus.BAD_CREDENTIALS, last.status());
            assertEquals(LoginService.MAX_FAILED_ATTEMPTS - i, last.remainingAttempts());
            assertNull(last.token());
        }

        assertEquals(attempts, f.admin.getFailedAttempts());
        assertNull(f.admin.getLockedUntil());
        assertEquals(LoginService.MAX_FAILED_ATTEMPTS - attempts, last.remainingAttempts());
    }

    @Test
    @DisplayName("TC-10 第 5 次连续失败 → 恰好达到阈值并锁定 15 分钟")
    void tc10_fifthFailure_locksExactlyFifteenMinutes() {
        f.failTimes("admin", 4);
        LoginResult fifth = f.wrongPassword("admin");

        assertEquals(LoginStatus.ACCOUNT_LOCKED, fifth.status());
        assertEquals(900L, fifth.lockRemainingSeconds());
        assertEquals("账号已锁定，请 15 分钟后再试", fifth.message());
        assertNull(fifth.token());
        assertNull(fifth.remainingAttempts());
        assertEquals(5, f.admin.getFailedAttempts());
        assertEquals(AuthFixture.BASE.plus(Duration.ofMinutes(15)), f.admin.getLockedUntil());
    }

    @Test
    @DisplayName("TC-11 锁定期内提交正确口令 → 仍拒绝并返回剩余锁定时间")
    void tc11_whileLocked_correctPasswordStillRejected() {
        f.failTimes("admin", 5);
        f.clock.advance(Duration.ofMinutes(1));

        LoginResult result = f.login("admin", ADMIN_PASSWORD);

        assertEquals(LoginStatus.ACCOUNT_LOCKED, result.status());
        assertEquals(840L, result.lockRemainingSeconds());
        assertEquals("账号已锁定，请 14 分钟后再试", result.message());
        assertNull(result.token());
        assertEquals(5, f.admin.getFailedAttempts());
    }

    @Test
    @DisplayName("TC-12 锁定到期边界 → 14:59 仍锁定，15:00 解锁并可登录")
    void tc12_lockExpiryBoundary_releasesExactlyOnTime() {
        f.failTimes("admin", 5);
        f.clock.advance(Duration.ofMinutes(14).plusSeconds(59));
        LoginResult justBefore = f.login("admin", ADMIN_PASSWORD);

        assertEquals(LoginStatus.ACCOUNT_LOCKED, justBefore.status());
        assertEquals(1L, justBefore.lockRemainingSeconds());
        assertEquals("账号已锁定，请 1 分钟后再试", justBefore.message());

        f.clock.advance(Duration.ofSeconds(1));
        LoginResult onTime = f.login("admin", ADMIN_PASSWORD);

        assertEquals(LoginStatus.SUCCESS, onTime.status());
        assertNotNull(onTime.token());
        assertEquals(0, f.admin.getFailedAttempts());
        assertNull(f.admin.getLockedUntil());
    }

    @Test
    @DisplayName("TC-13 成功登录重置连续失败计数，后续重新从 4 次剩余额度开始")
    void tc13_successResetsFailureCounter() {
        f.failTimes("admin", 3);
        assertEquals(3, f.admin.getFailedAttempts());

        LoginResult success = f.login("admin", ADMIN_PASSWORD);
        assertEquals(LoginStatus.SUCCESS, success.status());
        assertEquals(0, f.admin.getFailedAttempts());
        assertNull(f.admin.getLockedUntil());

        LoginResult afterReset = f.wrongPassword("admin");
        assertEquals(LoginStatus.BAD_CREDENTIALS, afterReset.status());
        assertEquals(4, afterReset.remainingAttempts());
        assertEquals(1, f.admin.getFailedAttempts());
    }

    @Test
    @DisplayName("TC-14 未勾选“记住我” → 会话令牌有效 30 分钟，到点失效")
    void tc14_sessionTokenExpiresAfterThirtyMinutes() {
        LoginResult result = f.login("admin", ADMIN_PASSWORD, false);

        assertEquals(AuthFixture.BASE.plus(Duration.ofMinutes(30)), result.tokenExpiresAt());
        f.clock.advance(Duration.ofMinutes(29).plusSeconds(59));
        assertEquals(Optional.of("u-admin"), f.tokens.resolve(result.token()));
        f.clock.advance(Duration.ofSeconds(1));
        assertEquals(Optional.empty(), f.tokens.resolve(result.token()));
    }

    @Test
    @DisplayName("TC-15 勾选“记住我” → 持久令牌有效 7 天，到点失效")
    void tc15_rememberMeTokenExpiresAfterSevenDays() {
        LoginResult result = f.login("admin", ADMIN_PASSWORD, true);

        assertEquals(AuthFixture.BASE.plus(Duration.ofDays(7)), result.tokenExpiresAt());
        f.clock.advance(Duration.ofDays(7).minusSeconds(1));
        assertEquals(Optional.of("u-admin"), f.tokens.resolve(result.token()));
        f.clock.advance(Duration.ofSeconds(1));
        assertEquals(Optional.empty(), f.tokens.resolve(result.token()));
    }

    @Test
    @DisplayName("TC-16 缺失验证码或验证码为空 → 登录被拦截，不消耗口令失败次数")
    void tc16_missingCaptcha_rejectedBeforePasswordCheck() {
        LoginResult noCaptcha = f.service.login(LoginRequest.of("admin", ADMIN_PASSWORD));
        CaptchaChallenge issued = f.issue();
        LoginResult blankCode = f.login("admin", ADMIN_PASSWORD, false, issued.id(), "   ");

        assertEquals(LoginStatus.CAPTCHA_INVALID, noCaptcha.status());
        assertEquals("请输入验证码", noCaptcha.message());
        assertEquals(LoginStatus.CAPTCHA_INVALID, blankCode.status());
        assertEquals("请输入验证码", blankCode.message());
        assertNull(noCaptcha.token());
        assertEquals(0, f.admin.getFailedAttempts());
    }

    @Test
    @DisplayName("TC-17 验证码错误/未知 → 拒绝登录且不计入密码失败次数")
    void tc17_wrongCaptcha_doesNotIncrementPasswordFailures() {
        CaptchaChallenge issued = f.issue();
        LoginResult wrongCode = f.login("admin", ADMIN_PASSWORD, false, issued.id(), "ZZZZ");
        LoginResult unknownId = f.login("admin", ADMIN_PASSWORD, false, "no-such-id", "ABCD");

        assertEquals(LoginStatus.CAPTCHA_INVALID, wrongCode.status());
        assertEquals("验证码错误或已过期", wrongCode.message());
        assertEquals(LoginStatus.CAPTCHA_INVALID, unknownId.status());
        assertEquals("验证码错误或已过期", unknownId.message());
        assertNull(wrongCode.token());
        assertEquals(0, f.admin.getFailedAttempts());
        assertNull(f.admin.getLockedUntil());
        assertEquals(LoginStatus.SUCCESS, f.login("admin", ADMIN_PASSWORD).status());
    }

    @Test
    @DisplayName("TC-18 验证码一次消费 → 同一挑战重放时被拒绝")
    void tc18_captchaIsSingleUse() {
        CaptchaChallenge issued = f.issue();
        LoginResult first = f.login("admin", ADMIN_PASSWORD, false, issued.id(), issued.code());
        LoginResult replay = f.login("admin", ADMIN_PASSWORD, false, issued.id(), issued.code());

        assertEquals(LoginStatus.SUCCESS, first.status());
        assertEquals(LoginStatus.CAPTCHA_INVALID, replay.status());
        assertEquals("验证码错误或已过期", replay.message());
        assertNull(replay.token());
    }

    @Test
    @DisplayName("TC-19 验证码 5 分钟 TTL → 4:59 可用，5:00 过期")
    void tc19_captchaExpiryBoundary() {
        CaptchaChallenge stillValid = f.issue();
        f.clock.advance(Duration.ofMinutes(4).plusSeconds(59));
        LoginResult accepted = f.login("admin", ADMIN_PASSWORD, stillValid);
        assertEquals(LoginStatus.SUCCESS, accepted.status());

        AuthFixture fresh = new AuthFixture();
        CaptchaChallenge expired = fresh.issue();
        fresh.clock.advance(Duration.ofMinutes(5));
        LoginResult rejected = fresh.login("admin", ADMIN_PASSWORD, expired);
        assertEquals(LoginStatus.CAPTCHA_INVALID, rejected.status());
        assertEquals("验证码错误或已过期", rejected.message());
        assertNull(rejected.token());
    }

    @Test
    @DisplayName("TC-20 口令安全存储 → PBKDF2 加盐哈希，非明文且不含明文片段")
    void tc20_passwordsStoredAsSaltedPbkdf2Hashes() {
        for (var entry : java.util.Map.of(
                "admin", ADMIN_PASSWORD,
                "alice", "Alice@2026",
                "pending", "Pending@2026",
                "pwd8", PWD8,
                "pwd64", PWD64).entrySet()) {
            String stored = f.repository.findByUsername(entry.getKey()).orElseThrow().getPasswordHash();
            assertTrue(stored.startsWith("pbkdf2_sha256$120000$"), "应带算法与迭代次数标识");
            assertFalse(stored.equals(entry.getValue()), "不得明文存储");
            assertFalse(stored.contains(entry.getValue()), "编码串不得包含明文");
            assertTrue(f.encoder.matches(entry.getValue(), stored));
            assertFalse(f.encoder.matches(entry.getValue() + "x", stored));
        }
        assertFalse(f.admin.getPasswordHash().equals(f.alice.getPasswordHash()));
    }
}
