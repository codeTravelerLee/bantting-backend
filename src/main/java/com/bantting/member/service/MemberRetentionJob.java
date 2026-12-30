package com.bantting.member.service;

import com.bantting.member.repository.WithdrawnMemberRetentionRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 탈퇴 보관 기간(1년)이 지난 정보 파기. 매일 새벽 (KST 04:30). */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bantting.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class MemberRetentionJob {

    private final WithdrawnMemberRetentionRepository repository;
    private final Clock clock;

    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    @SchedulerLock(name = "member.retentionPurge", lockAtMostFor = "PT30M")
    @Transactional
    public void purge() {
        repository.deleteExpired(clock.instant());
    }
}
