package com.bantting.global.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * qa/prod에서 Vault 값이 빠졌는데 로컬 기본값(application.yml)으로 조용히 뜨는 걸 막음.
 * 하나라도 비었거나 로컬용 값이면 기동 실패 → 파드가 Ready가 안 되고 롤링 업데이트가 멈춤 (기존 파드는 그대로).
 * 오류 메시지엔 키 이름만 넣음. 값은 절대 로그에 남기지 않음.
 */
@Component
public class DeploySecretsGuard {

    /** 속성 → 로컬 기본값(이 값이면 Vault 주입이 안 된 것). 빈 값은 항상 실패 */
    static final Map<String, String> REQUIRED = Map.of(
            "spring.datasource.password", "bantting",
            "spring.data.redis.password", "",
            "bantting.storage.access-key", "bantting",
            "bantting.storage.secret-key", "bantting-local",
            "bantting.admin.totp-encryption-key", "",
            "bantting.oauth2.google.client-secret", "local-google-secret",
            "bantting.oauth2.kakao.client-secret", "local-kakao-secret");

    public DeploySecretsGuard(Environment env) {
        String stage = env.getProperty("bantting.env", "local");
        boolean migrateOnly = env.getProperty("bantting.migrate-only", Boolean.class, false);
        if (!(stage.equals("qa") || stage.equals("prod")) || migrateOnly) {
            return; // 로컬·테스트, 그리고 DDL 계정만 받는 마이그레이션 Job은 검사하지 않음
        }
        List<String> missing = missing(env);
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Vault 시크릿이 주입되지 않았어요 (" + stage + "): " + missing
                    + " — bantting-config/docs/secrets.md 참고");
        }
    }

    static List<String> missing(Environment env) {
        List<String> missing = new ArrayList<>();
        REQUIRED.forEach((key, localDefault) -> {
            String value = env.getProperty(key);
            if (value == null || value.isBlank() || value.equals(localDefault)) {
                missing.add(key);
            }
        });
        missing.sort(null);
        return missing;
    }
}
