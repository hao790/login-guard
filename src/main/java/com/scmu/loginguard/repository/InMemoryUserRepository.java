package com.scmu.loginguard.repository;

import com.scmu.loginguard.domain.UserAccount;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** 实验用内存仓储；返回同一账户实例，因此锁定状态在多次登录间保持。 */
public final class InMemoryUserRepository implements UserRepository {
    private final Map<String, UserAccount> accounts = new LinkedHashMap<>();

    public InMemoryUserRepository(Collection<UserAccount> accounts) {
        for (UserAccount account : accounts) {
            if (this.accounts.putIfAbsent(account.getUsername(), account) != null) {
                throw new IllegalArgumentException("重复账号: " + account.getUsername());
            }
        }
    }

    @Override
    public Optional<UserAccount> findByUsername(String username) {
        return Optional.ofNullable(accounts.get(username));
    }
}
