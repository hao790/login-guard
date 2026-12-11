package com.scmu.loginguard.security;

import com.scmu.loginguard.support.MutableClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryCaptchaServiceTest {
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T08:00:00Z"));
    private final InMemoryCaptchaService captcha = new InMemoryCaptchaService(clock);

    @Test
    @DisplayName("UT-CAP-01 每次签发 4 位验证码、唯一 ID 且 TTL 为 5 分钟")
    void issuesDistinctFourCharacterChallenges() {
        CaptchaChallenge first = captcha.issue();
        CaptchaChallenge second = captcha.issue();

        assertEquals(4, first.code().length());
        assertTrue(first.code().matches("[A-HJ-NP-Z2-9]{4}"));
        assertNotEquals(first.id(), second.id());
        assertEquals(clock.instant().plus(Duration.ofMinutes(5)), first.expiresAt());
    }

    @Test
    @DisplayName("UT-CAP-02 校验忽略大小写和首尾空格")
    void verificationIsCaseInsensitiveAndTrimmed() {
        CaptchaChallenge challenge = captcha.issue();
        assertTrue(captcha.verify(challenge.id(), "  " + challenge.code().toLowerCase() + "  "));
    }

    @Test
    @DisplayName("UT-CAP-03 空参数、未知 ID 与重复消费均被拒绝")
    void invalidOrReplayedChallengesAreRejected() {
        assertFalse(captcha.verify(null, "ABCD"));
        assertFalse(captcha.verify("", "ABCD"));
        assertFalse(captcha.verify("id", null));
        assertFalse(captcha.verify("id", " "));
        assertFalse(captcha.verify("unknown", "ABCD"));

        CaptchaChallenge challenge = captcha.issue();
        assertTrue(captcha.verify(challenge.id(), challenge.code()));
        assertFalse(captcha.verify(challenge.id(), challenge.code()));
    }
}
