package com.bantting.notification.service;

import com.bantting.notification.repository.NotificationRepository;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 90일 지난 알림 삭제 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bantting.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationRetentionJob {

    private final NotificationRepository repository;
    private final TransactionTemplate tx;
    private final Clock clock;

    @Scheduled(cron = "0 0 5 * * *", zone = "Asia/Seoul")
    @SchedulerLock(name = "notification.retention", lockAtMostFor = "PT1H")
    public void purge() {
        var before = clock.instant().minus(Duration.ofDays(90));
        int deleted;
        do {
            Integer n = tx.execute(status -> repository.deleteOlderThan(before));
            deleted = n == null ? 0 : n;
        } while (deleted > 0);
    }
}
