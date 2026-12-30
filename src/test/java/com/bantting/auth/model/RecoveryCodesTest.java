package com.bantting.auth.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecoveryCodesTest {

    @Test
    void 열_개를_헷갈리는_글자_없이_5_5로_만든다() {
        List<String> codes = RecoveryCodes.generate();
        assertThat(codes).hasSize(10);
        assertThat(new HashSet<>(codes)).hasSize(10);
        assertThat(codes).allMatch(c -> c.matches("[A-HJKMNP-Z2-9]{5}-[A-HJKMNP-Z2-9]{5}"));
    }

    @Test
    void 소문자_공백_하이픈이_달라도_같은_코드() {
        assertThat(RecoveryCodes.hash("abcde fghjk")).isEqualTo(RecoveryCodes.hash("ABCDE-FGHJK"));
        assertThat(RecoveryCodes.looksLikeRecoveryCode("abcde-fghjk")).isTrue();
        assertThat(RecoveryCodes.looksLikeRecoveryCode("123456")).isFalse();
    }
}
