package com.scmu.loginguard.security;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** 随机不可猜测令牌 + 服务端过期校验。 */
public final class InMemoryTokenStore implements TokenStore {
    private final Clock clock;
    private final SecureRandom random;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public InMemoryTokenStore(Clock clock) {
        this.clock = clock;
        this.random = new SecureRandom();
    }

    @Override
    public String issue(String userId, Duration ttl) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        sessions.put(token, new Session(userId, now.plus(ttl)));
        return token;
    }

    @Override
    public Optional<String> resolve(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Session session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (!clock.instant().isBefore(session.expiresAt())) {
            sessions.remove(token);
            return Optional.empty();
        }
        return Optional.of(session.userId());
    }

    private record Session(String userId, Instant expiresAt) {
    }
}
