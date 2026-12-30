package com.bantting.post.service;

import com.bantting.global.storage.ObjectStorage;
import com.bantting.post.model.PostImage;
import com.bantting.post.repository.PostImageRepository;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 1) 업로드만 하고 글에 안 붙인 파일 (1시간 지남) → 바로 삭제
 * 2) 글에서 뺀 사진 (30일 지남) → 파일 삭제 후 행도 삭제. 30일은 신고 처리 때 증거로 보기 위함
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bantting.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class PostImageCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(PostImageCleanupJob.class);
    static final Duration RETENTION = Duration.ofDays(30);

    private final PostImageService imageService;
    private final PostImageRepository imageRepository;
    private final ObjectStorage storage;
    private final Clock clock;

    @Scheduled(cron = "0 17 * * * *")
    @SchedulerLock(name = "post.image-cleanup", lockAtMostFor = "PT20M")
    public void run() {
        for (String key : imageService.expiredPendingKeys(500)) {
            try {
                storage.delete(key);
                imageService.forgetPending(key);
            } catch (RuntimeException e) {
                log.warn("Pending image delete failed", e);
            }
        }
        for (PostImage image : imageRepository.findByDeletedAtBefore(clock.instant().minus(RETENTION), Limit.of(500))) {
            try {
                storage.delete(image.getObjectKey());
                imageRepository.delete(image);
            } catch (RuntimeException e) {
                log.warn("Image delete failed: id={}", image.getId(), e);
            }
        }
    }
}
