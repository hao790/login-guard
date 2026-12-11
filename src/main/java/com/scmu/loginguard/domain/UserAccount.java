package com.scmu.loginguard.domain;

import java.time.Instant;

/** 账户聚合：保存凭据哈希、激活状态与连续失败/锁定状态。 */
public final class UserAccount {
    private final String id;
    private final String username;
    private final String displayName;
    private final String passwordHash;
    private final boolean active;
    private int failedAttempts;
    private Instant lockedUntil;

    public UserAccount(String id, String username, String displayName, String passwordHash, boolean active) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isActive() {
        return active;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public void setFailedAttempts(int failedAttempts) {
        this.failedAttempts = failedAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Instant lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public void resetFailures() {
        this.failedAttempts = 0;
        this.lockedUntil = null;
    }
}
