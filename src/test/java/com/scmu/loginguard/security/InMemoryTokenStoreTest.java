package com.scmu.loginguard.security;

import com.scmu.loginguard.support.MutableClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryTokenStoreTest {
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T08:00:00Z"));
    private final InMemoryTokenStore store = new InMemoryTokenStore(clock);

    @Test
    @DisplayName("UT-TOK-01 令牌为 43 字符 Base64URL 且每次签发都不同")
    void issuedTokensAreRandomAndUrlSafe() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            String token = store.issue("u-admin", Duration.ofMinutes(30));
            assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
            tokens.add(token);
        }
        assertEquals(20, tokens.size());
    }

    @Test
    @DisplayName("UT-TOK-02 空令牌、未知令牌返回空；过期令牌被撤销")
    void invalidAndExpiredTokensAreRejected() {
        assertTrue(store.resolve(null).isEmpty());
        assertTrue(store.resolve("").isEmpty());
        assertTrue(store.resolve("not-a-token").isEmpty());

        String token = store.issue("u-admin", Duration.ofSeconds(10));
        assertEquals(Optional.of("u-admin"), store.resolve(token));
        clock.advance(Duration.ofSeconds(10));
        assertTrue(store.resolve(token).isEmpty());
        assertTrue(store.resolve(token).isEmpty());
    }

    @Test
    @DisplayName("UT-TOK-03 不同用户/不同 TTL 的令牌互不干扰")
    void sessionsAreIsolated() {
        String longLived = store.issue("u-admin", Duration.ofDays(7));
        String shortLived = store.issue("u-alice", Duration.ofMinutes(1));
        assertNotEquals(longLived, shortLived);

        clock.advance(Duration.ofMinutes(1));
        assertEquals(Optional.of("u-admin"), store.resolve(longLived));
        assertTrue(store.resolve(shortLived).isEmpty());
    }
}
