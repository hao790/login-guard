package com.scmu.loginguard.domain;

/** 登录请求；captchaId/captchaCode 为 CR-01 引入的图形验证码字段。 */
public record LoginRequest(
        String username,
        String password,
        boolean rememberMe,
        String captchaId,
        String captchaCode) {

    public static LoginRequest of(String username, String password) {
        return new LoginRequest(username, password, false, null, null);
    }

    public LoginRequest withCaptcha(String captchaId, String captchaCode) {
        return new LoginRequest(username, password, rememberMe, captchaId, captchaCode);
    }
}
