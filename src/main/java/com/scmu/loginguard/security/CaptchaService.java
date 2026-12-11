package com.scmu.loginguard.security;

public interface CaptchaService {
    CaptchaChallenge issue();

    /** 校验并消费验证码；同一挑战只能通过一次。 */
    boolean verify(String captchaId, String captchaCode);
}
