package com.scmu.loginguard.service;

import com.scmu.loginguard.domain.LoginRequest;
import com.scmu.loginguard.domain.LoginResult;
import com.scmu.loginguard.domain.LoginStatus;
import com.scmu.loginguard.domain.UserAccount;
import com.scmu.loginguard.repository.UserRepository;
import com.scmu.loginguard.security.CaptchaService;
import com.scmu.loginguard.security.PasswordEncoder;
import com.scmu.loginguard.security.TokenStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 登录用例编排：输入校验 → 图形验证码 → 账户状态 → 口令校验 → 失败计数/锁定 → 令牌签发。
 * 业务规则：连续失败 5 次锁定 15 分钟；会话令牌 30 分钟，记住我令牌 7 天。
 */
public final class LoginService {
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    public static final Duration SESSION_TTL = Duration.ofMinutes(30);
    public static final Duration REMEMBER_TTL = Duration.ofDays(7);
    public static final int MIN_USERNAME_LENGTH = 3;
    public static final int MAX_USERNAME_LENGTH = 32;
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 64;
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]+");
    private static final String CREDENTIAL_ERROR = "账号或密码错误";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CaptchaService captchaService;
    private final TokenStore tokenStore;
    private final Clock clock;

    public LoginService(UserRepository userRepository,
                        PasswordEncoder passwordEncoder,
                        CaptchaService captchaService,
                        TokenStore tokenStore,
                        Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.captchaService = captchaService;
        this.tokenStore = tokenStore;
        this.clock = clock;
    }

    public LoginResult login(LoginRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("登录请求不能为空");
        }
        String username = request.username() == null ? "" : request.username().trim();
        String password = request.password() == null ? "" : request.password();

        LoginResult validation = validateInput(username, password, request);
        if (validation != null) {
            return validation;
        }

        Optional<UserAccount> found = userRepository.findByUsername(username);
        if (found.isEmpty()) {
            return LoginResult.badCredentials(CREDENTIAL_ERROR, null);
        }
        UserAccount account = found.get();
        Instant now = clock.instant();

        if (isLocked(account, now)) {
            return lockedResult(account, now);
        }
        if (account.getLockedUntil() != null) {
            account.resetFailures();
        }

        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            return recordFailure(account, now);
        }
        if (!account.isActive()) {
            return LoginResult.inactive();
        }

        account.resetFailures();
        Duration ttl = request.rememberMe() ? REMEMBER_TTL : SESSION_TTL;
        String token = tokenStore.issue(account.getId(), ttl);
        return LoginResult.success(token, now.plus(ttl));
    }

    private LoginResult validateInput(String username, String password, LoginRequest request) {
        if (username.isEmpty()) {
            return LoginResult.validationError("请输入账号");
        }
        if (username.length() < MIN_USERNAME_LENGTH || username.length() > MAX_USERNAME_LENGTH
                || !USERNAME_PATTERN.matcher(username).matches()) {
            return LoginResult.validationError("账号格式不正确（3–32 位字母、数字或下划线）");
        }
        if (password.isBlank()) {
            return LoginResult.validationError("请输入密码");
        }
        if (password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            return LoginResult.validationError("密码长度需为 8–64 位");
        }
        if (password.chars().anyMatch(Character::isWhitespace)) {
            return LoginResult.validationError("密码不能包含空白字符");
        }
        if (request.captchaId() == null || request.captchaId().isBlank()
                || request.captchaCode() == null || request.captchaCode().isBlank()) {
            return LoginResult.captchaInvalid("请输入验证码");
        }
        if (!captchaService.verify(request.captchaId(), request.captchaCode())) {
            return LoginResult.captchaInvalid("验证码错误或已过期");
        }
        return null;
    }

    private LoginResult recordFailure(UserAccount account, Instant now) {
        int attempts = account.getFailedAttempts() + 1;
        account.setFailedAttempts(attempts);
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            account.setLockedUntil(now.plus(LOCK_DURATION));
            return lockedResult(account, now);
        }
        return LoginResult.badCredentials(CREDENTIAL_ERROR, MAX_FAILED_ATTEMPTS - attempts);
    }

    private LoginResult lockedResult(UserAccount account, Instant now) {
        long millis = Duration.between(now, account.getLockedUntil()).toMillis();
        return LoginResult.locked(Math.max(1, (millis + 999) / 1000));
    }

    private static boolean isLocked(UserAccount account, Instant now) {
        return account.getLockedUntil() != null && now.isBefore(account.getLockedUntil());
    }
}
