package com.scmu.loginguard.repository;

import com.scmu.loginguard.domain.UserAccount;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryUserRepositoryTest {
    private final UserAccount account = new UserAccount("u-1", "admin", "管理员", "hash", true);

    @Test
    @DisplayName("UT-REP-01 按用户名查找返回同一账户实例，不存在时返回空")
    void findsAccountAndPreservesState() {
        InMemoryUserRepository repository = new InMemoryUserRepository(List.of(account));
        assertSame(account, repository.findByUsername("admin").orElseThrow());
        assertTrue(repository.findByUsername("nobody").isEmpty());
        assertTrue(repository.findByUsername(null).isEmpty());
    }

    @Test
    @DisplayName("UT-REP-02 重复用户名在初始化时被拒绝")
    void rejectsDuplicateUsernames() {
        UserAccount duplicate = new UserAccount("u-2", "admin", "重复", "hash2", true);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new InMemoryUserRepository(List.of(account, duplicate)));
        assertEquals("重复账号: admin", error.getMessage());
    }
}
