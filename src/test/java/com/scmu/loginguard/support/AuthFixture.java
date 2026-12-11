package com.scmu.loginguard.support;

import com.scmu.loginguard.domain.LoginRequest;
import com.scmu.loginguard.domain.LoginResult;
import com.scmu.loginguard.domain.UserAccount;
import com.scmu.loginguard.repository.InMemoryUserRepository;
import com.scmu.loginguard.security.CaptchaChallenge;
import com.scmu.loginguard.security.InMemoryCaptchaService;
import com.scmu.loginguard.security.InMemoryTokenStore;
import com.scmu.loginguard.security.PasswordEncoder;
import com.scmu.loginguard.service.LoginService;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 每个测试方法使用独立夹具，避免锁定次数与验证码状态串扰。 */
public final class AuthFixture {
    public static final Instant BASE = Instant.parse("2026-12-12T08:00:00Z");
    public static final String ADMIN_PASSWORD = "Admin@2026";
    public static final String ALICE_PASSWORD = "Alice@2026";
    public static final String PENDING_PASSWORD = "Pending@2026";
    public static final String PWD8 = "Abcd1234";
    public static final String PWD64 = "A1" + "b".repeat(62);
    public static final String USERNAME_32 = "u".repeat(32);

    private static final PasswordEncoder HASHER = new PasswordEncoder();
    private static final Map<String, String> HASHES = Map.of(
            ADMIN_PASSWORD, HASHER.encode(ADMIN_PASSWORD),
            ALICE_PASSWORD, HASHER.encode(ALICE_PASSWORD),
            PENDING_PASSWORD, HASHER.encode(PENDING_PASSWORD),
            "Abc@12345", HASHER.encode("Abc@12345"),
            "UserId@2026", HASHER.encode("UserId@2026"),
            PWD8, HASHER.encode(PWD8),
            PWD64, HASHER.encode(PWD64));

    public final MutableClock clock = new MutableClock(BASE);
    public final PasswordEncoder encoder = new PasswordEncoder();
    public final InMemoryCaptchaService captcha = new InMemoryCaptchaService(clock);
    public final InMemoryTokenStore tokens = new InMemoryTokenStore(clock);
    public final UserAccount admin = new UserAccount("u-admin", "admin", "系统管理员", HASHES.get(ADMIN_PASSWORD), true);
    public final UserAccount alice = new UserAccount("u-alice", "alice", "普通用户 Alice", HASHES.get(ALICE_PASSWORD), true);
    public final UserAccount pending = new UserAccount("u-pending", "pending", "待激活用户", HASHES.get(PENDING_PASSWORD), false);
    public final UserAccount shortName = new UserAccount("u-abc", "abc", "短账号", HASHES.get("Abc@12345"), true);
    public final UserAccount maxName = new UserAccount("u-32", USERNAME_32, "最长账号", HASHES.get("UserId@2026"), true);
    public final UserAccount pwd8 = new UserAccount("u-pwd8", "pwd8", "八位密码用户", HASHES.get(PWD8), true);
    public final UserAccount pwd64 = new UserAccount("u-pwd64", "pwd64", "六十四位密码用户", HASHES.get(PWD64), true);
    public final InMemoryUserRepository repository = new InMemoryUserRepository(
            List.of(admin, alice, pending, shortName, maxName, pwd8, pwd64));
    public final LoginService service = new LoginService(repository, encoder, captcha, tokens, clock);

    public CaptchaChallenge issue() {
        return captcha.issue();
    }

    public LoginResult login(String username, String password) {
        return login(username, password, false);
    }

    public LoginResult login(String username, String password, boolean rememberMe) {
        CaptchaChallenge challenge = issue();
        return login(username, password, rememberMe, challenge.id(), challenge.code());
    }

    public LoginResult login(String username, String password, CaptchaChallenge challenge) {
        return login(username, password, false, challenge.id(), challenge.code());
    }

    public LoginResult login(String username, String password, boolean rememberMe, String captchaId, String captchaCode) {
        return service.login(new LoginRequest(username, password, rememberMe, captchaId, captchaCode));
    }

    public LoginResult wrongPassword(String username) {
        return login(username, "Wrong@2026");
    }

    public void failTimes(String username, int times) {
        for (int i = 0; i < times; i++) {
            wrongPassword(username);
        }
    }
}
