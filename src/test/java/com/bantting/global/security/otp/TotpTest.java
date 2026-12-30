package com.bantting.global.security.otp;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TotpTest {

    static final byte[] RFC_SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    /** RFC 6238 부록 B (SHA1) 값의 끝 6자리 — 구글 OTP 등 인증 앱과 같은 계산인지 고정함 */
    @ParameterizedTest
    @CsvSource({
        "59, 287082",
        "1111111109, 081804",
        "1111111111, 050471",
        "1234567890, 005924",
        "2000000000, 279037",
        "20000000000, 353130",
    })
    void RFC_6238_테스트_벡터(long epochSeconds, String expected) {
        assertThat(Totp.code(RFC_SECRET, Totp.step(epochSeconds))).isEqualTo(expected);
    }

    @Test
    void 앞뒤_30초까지는_받고_그_밖은_거절한다() {
        long now = 1_700_000_000L;
        String previous = Totp.code(RFC_SECRET, Totp.step(now) - 1);
        String old = Totp.code(RFC_SECRET, Totp.step(now) - 2);
        assertThat(Totp.verify(RFC_SECRET, previous, now)).isEqualTo(Totp.step(now) - 1);
        assertThat(Totp.verify(RFC_SECRET, old, now)).isEqualTo(-1);
    }

    @Test
    void 인증_앱_등록_주소() {
        assertThat(Totp.base32(RFC_SECRET)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(Totp.otpauthUri(RFC_SECRET, "hong@skku.edu"))
                .startsWith("otpauth://totp/")
                // RFC 6238 공개 테스트 시크릿("12345678901234567890")이라 비밀값이 아님
                .contains("secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ") // gitleaks:allow
                .contains("digits=6&period=30");
    }
}
