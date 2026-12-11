package com.scmu.loginguard.service;

import com.scmu.loginguard.domain.LoginStatus;
import com.scmu.loginguard.support.AuthFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginServiceGuardTest {
    @Test
    @DisplayName("UT-LOG-01 空登录请求由防御性断言拒绝")
    void nullRequestRejected() {
        AuthFixture f = new AuthFixture();
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> f.service.login(null));
        assertEquals("登录请求不能为空", error.getMessage());
    }

    @Test
    @DisplayName("UT-LOG-02 非活跃账号的密码错误仍按普通失败计数")
    void wrongPasswordOnInactiveAccountIsCounted() {
        AuthFixture f = new AuthFixture();
        var result = f.wrongPassword("pending");
        assertEquals(LoginStatus.BAD_CREDENTIALS, result.status());
        assertEquals(1, f.pending.getFailedAttempts());
    }

    @Test
    @DisplayName("UT-LOG-03 账号名两端空格会被裁剪后匹配")
    void usernameIsTrimmed() {
        AuthFixture f = new AuthFixture();
        assertTrue(f.login("  admin  ", AuthFixture.ADMIN_PASSWORD).isSuccess());
    }
}
