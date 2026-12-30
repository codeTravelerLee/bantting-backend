package com.bantting.chat.service;

import com.bantting.chat.repository.ChatMessageRepository;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 1년 지난 채팅 삭제 (DB-08). 5000건씩 나눠 지워 긴 잠금을 피함. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bantting.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class ChatRetentionJob {

    private final ChatMessageRepository repository;
    private final TransactionTemplate tx;
    private final Clock clock;

    @Scheduled(cron = "0 45 4 * * *", zone = "Asia/Seoul")
    @SchedulerLock(name = "chat.retention", lockAtMostFor = "PT1H")
    public void purge() {
        var before = clock.instant().minus(Duration.ofDays(365));
        int deleted;
        do {
            Integer n = tx.execute(status -> repository.deleteOlderThan(before));
            deleted = n == null ? 0 : n;
        } while (deleted > 0);
    }
}
