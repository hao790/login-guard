package com.scmu.loginguard.domain;

/** 登录结果的稳定状态码，供前端和测试断言使用。 */
public enum LoginStatus {
    SUCCESS,
    VALIDATION_ERROR,
    CAPTCHA_INVALID,
    BAD_CREDENTIALS,
    ACCOUNT_LOCKED,
    ACCOUNT_INACTIVE
}
