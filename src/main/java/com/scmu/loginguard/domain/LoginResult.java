package com.scmu.loginguard.domain;

import java.time.Instant;

/** 登录响应。失败时 token 为 null；剩余尝试次数/锁定秒数按场景填充。 */
public record LoginResult(
        LoginStatus status,
        String message,
        String token,
        Instant tokenExpiresAt,
        Integer remainingAttempts,
        Long lockRemainingSeconds) {

    public boolean isSuccess() {
        return status == LoginStatus.SUCCESS;
    }

    public static LoginResult success(String token, Instant expiresAt) {
        return new LoginResult(LoginStatus.SUCCESS, "登录成功", token, expiresAt, null, null);
    }

    public static LoginResult validationError(String message) {
        return new LoginResult(LoginStatus.VALIDATION_ERROR, message, null, null, null, null);
    }

    public static LoginResult captchaInvalid(String message) {
        return new LoginResult(LoginStatus.CAPTCHA_INVALID, message, null, null, null, null);
    }

    public static LoginResult badCredentials(String message, Integer remainingAttempts) {
        return new LoginResult(LoginStatus.BAD_CREDENTIALS, message, null, null, remainingAttempts, null);
    }

    public static LoginResult locked(long remainingSeconds) {
        long minutes = Math.max(1, (remainingSeconds + 59) / 60);
        return new LoginResult(
                LoginStatus.ACCOUNT_LOCKED,
                "账号已锁定，请 " + minutes + " 分钟后再试",
                null, null, null, remainingSeconds);
    }

    public static LoginResult inactive() {
        return new LoginResult(LoginStatus.ACCOUNT_INACTIVE, "账号未激活，请先激活", null, null, null, null);
    }
}
