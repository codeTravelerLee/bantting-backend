package com.bantting.global.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DeploySecretsGuardTest {

    @Test
    void 로컬은_검사하지_않는다() {
        assertThatCode(() -> new DeploySecretsGuard(new MockEnvironment())).doesNotThrowAnyException();
    }

    @Test
    void prod에서_로컬_기본값이면_이름만_알려주고_실패한다() {
        MockEnvironment env = filled("prod").withProperty("bantting.storage.secret-key", "bantting-local");

        assertThatThrownBy(() -> new DeploySecretsGuard(env))
                .hasMessageContaining("bantting.storage.secret-key")
                .hasMessageNotContaining("s3cr3t");
    }

    @Test
    void 마이그레이션_Job은_DDL_계정만_받으므로_건너뛴다() {
        MockEnvironment env = new MockEnvironment().withProperty("bantting.env", "prod").withProperty("bantting.migrate-only", "true");
        assertThatCode(() -> new DeploySecretsGuard(env)).doesNotThrowAnyException();
    }

    @Test
    void 전부_있으면_통과() {
        assertThatCode(() -> new DeploySecretsGuard(filled("qa"))).doesNotThrowAnyException();
    }

    private static MockEnvironment filled(String stage) {
        MockEnvironment env = new MockEnvironment().withProperty("bantting.env", stage);
        DeploySecretsGuard.REQUIRED.keySet().forEach(k -> env.withProperty(k, "s3cr3t"));
        return env;
    }
}
