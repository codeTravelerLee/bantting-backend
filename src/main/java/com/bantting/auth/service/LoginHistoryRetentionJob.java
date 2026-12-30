package com.bantting.auth.service;

import com.bantting.auth.repository.LoginHistoryRepository;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 로그인 기록 1년 보관 (통신비밀보호법상 로그 기록 3개월 이상 — 넉넉히 1년) */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bantting.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class LoginHistoryRetentionJob {

    private final LoginHistoryRepository repository;
    private final TransactionTemplate tx;
    private final Clock clock;

    @Scheduled(cron = "0 15 5 * * *", zone = "Asia/Seoul")
    @SchedulerLock(name = "auth.loginHistoryRetention", lockAtMostFor = "PT1H")
    public void purge() {
        var before = clock.instant().minus(Duration.ofDays(365));
        int deleted;
        do {
            Integer n = tx.execute(status -> repository.deleteOlderThan(before));
            deleted = n == null ? 0 : n;
        } while (deleted > 0);
    }
}
