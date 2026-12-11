package com.scmu.loginguard.security;

import java.time.Duration;
import java.util.Optional;

public interface TokenStore {
    String issue(String userId, Duration ttl);

    /** 有效时返回 userId，否则返回空。 */
    Optional<String> resolve(String token);
}
