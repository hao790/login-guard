package com.scmu.loginguard.security;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 内存图形验证码服务：4 位字符、5 分钟有效、一次消费。 */
public final class InMemoryCaptchaService implements CaptchaService {
    public static final Duration DEFAULT_TTL = Duration.ofMinutes(5);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 4;

    private final Clock clock;
    private final SecureRandom random;
    private final Duration ttl;
    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

    public InMemoryCaptchaService(Clock clock) {
        this(clock, new SecureRandom(), DEFAULT_TTL);
    }

    InMemoryCaptchaService(Clock clock, SecureRandom random, Duration ttl) {
        this.clock = clock;
        this.random = random;
        this.ttl = ttl;
    }

    @Override
    public CaptchaChallenge issue() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        Instant now = clock.instant();
        String id = UUID.randomUUID().toString();
        Instant expiresAt = now.plus(ttl);
        challenges.put(id, new Challenge(code.toString(), expiresAt));
        return new CaptchaChallenge(id, code.toString(), expiresAt);
    }

    @Override
    public boolean verify(String captchaId, String captchaCode) {
        if (captchaId == null || captchaId.isBlank() || captchaCode == null || captchaCode.isBlank()) {
            return false;
        }
        Challenge challenge = challenges.remove(captchaId);
        if (challenge == null || !clock.instant().isBefore(challenge.expiresAt())) {
            return false;
        }
        return challenge.code().equalsIgnoreCase(captchaCode.trim());
    }

    private record Challenge(String code, Instant expiresAt) {
    }
}
