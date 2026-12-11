package com.scmu.loginguard.security;

import java.time.Instant;

/** 图形验证码挑战；code 仅由服务端在签发时持有，测试用它模拟用户输入。 */
public record CaptchaChallenge(String id, String code, Instant expiresAt) {
}
