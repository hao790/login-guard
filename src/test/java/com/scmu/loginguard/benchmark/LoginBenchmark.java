package com.scmu.loginguard.benchmark;

import com.scmu.loginguard.domain.LoginResult;
import com.scmu.loginguard.security.CaptchaChallenge;
import com.scmu.loginguard.support.AuthFixture;

import java.util.Arrays;

/**
 * 性能验收辅助程序（不是 JUnit 用例）：
 * 预热后重复执行“签发验证码 + 正确口令登录”，输出平均值与 P95，供 NFR-PERF-01 计时测试引用。
 */
public final class LoginBenchmark {
    private LoginBenchmark() {
    }

    public static void main(String[] args) {
        AuthFixture fixture = new AuthFixture();
        for (int i = 0; i < 30; i++) {
            oneLogin(fixture);
        }
        int samples = 200;
        long[] elapsedNanos = new long[samples];
        for (int i = 0; i < samples; i++) {
            long start = System.nanoTime();
            LoginResult result = oneLogin(fixture);
            elapsedNanos[i] = System.nanoTime() - start;
            if (!result.isSuccess()) {
                throw new IllegalStateException("benchmark login failed: " + result);
            }
        }
        Arrays.sort(elapsedNanos);
        double averageMs = Arrays.stream(elapsedNanos).average().orElseThrow() / 1_000_000.0;
        double p95Ms = elapsedNanos[(int) Math.ceil(samples * 0.95) - 1] / 1_000_000.0;
        double maxMs = elapsedNanos[samples - 1] / 1_000_000.0;
        System.out.printf("samples=%d averageMs=%.2f p95Ms=%.2f maxMs=%.2f%n", samples, averageMs, p95Ms, maxMs);
    }

    private static LoginResult oneLogin(AuthFixture fixture) {
        CaptchaChallenge captcha = fixture.issue();
        return fixture.login("admin", AuthFixture.ADMIN_PASSWORD, false, captcha.id(), captcha.code());
    }
}
