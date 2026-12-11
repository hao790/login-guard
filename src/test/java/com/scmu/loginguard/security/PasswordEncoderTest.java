package com.scmu.loginguard.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordEncoderTest {
    private final PasswordEncoder encoder = new PasswordEncoder(1_000);

    @Test
    @DisplayName("UT-PWD-01 同一明文两次编码因随机盐不同而不同，但都可验证")
    void saltedHashesAreUniqueAndVerifiable() {
        String first = encoder.encode("Secret@2026");
        String second = encoder.encode("Secret@2026");

        assertNotEquals(first, second);
        assertTrue(first.matches("pbkdf2_sha256\\$1000\\$[A-Za-z0-9+/]+\\$[A-Za-z0-9+/]+"));
        assertTrue(encoder.matches("Secret@2026", first));
        assertTrue(encoder.matches("Secret@2026", second));
    }

    @Test
    @DisplayName("UT-PWD-02 口令错误或为 null 时验证失败")
    void wrongOrNullPasswordNeverMatches() {
        String encoded = encoder.encode("Secret@2026");
        assertFalse(encoder.matches("Secret@2027", encoded));
        assertFalse(encoder.matches(null, encoded));
        assertFalse(encoder.matches("Secret@2026", null));
    }

    @ParameterizedTest(name = "UT-PWD-03 非法编码串[{0}] → false")
    @NullSource
    @ValueSource(strings = {
            "",
            "secret",
            "md5$5f4dcc3b5aa765d61d8327deb882cf99",
            "pbkdf2_sha256$abc$c2FsdA$aGFzaA",
            "pbkdf2_sha256$999$c2FsdA$aGFzaA",
            "pbkdf2_sha256$1000$!!!$aGFzaA",
            "pbkdf2_sha256$1000$c2FsdA$!!!",
            "pbkdf2_sha256$1000$c2FsdA",
            "pbkdf2_sha256$1000$c2FsdA$aGFzaA$extra"
    })
    void malformedHashesAreRejected(String encoded) {
        assertFalse(encoder.matches("whatever", encoded));
    }

    @Test
    @DisplayName("UT-PWD-04 空明文或过低迭代次数在编码阶段被拒绝")
    void encoderRejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(null));
        assertThrows(IllegalArgumentException.class, () -> encoder.encode(""));
        assertThrows(IllegalArgumentException.class, () -> new PasswordEncoder(999));
    }
}
