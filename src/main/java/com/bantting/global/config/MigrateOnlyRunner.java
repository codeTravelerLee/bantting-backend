package com.bantting.global.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * migrate 프로필: Flyway 마이그레이션만 실행하고 종료함.
 * ArgoCD PreSync Job이 DDL 권한 계정으로 이 모드를 실행하고, 앱 파드는 DDL 권한이 없음 (CD-12).
 */
@Component
@ConditionalOnProperty(name = "bantting.migrate-only", havingValue = "true")
public class MigrateOnlyRunner implements ApplicationRunner {

    private final ConfigurableApplicationContext context;

    public MigrateOnlyRunner(ConfigurableApplicationContext context) {
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Flyway는 컨텍스트 초기화 중에 이미 실행됐음. 성공했으면 0으로 종료함.
        System.exit(SpringApplication.exit(context, () -> 0));
    }
}
