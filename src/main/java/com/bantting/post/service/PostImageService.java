package com.bantting.post.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.id.UuidV7;
import com.bantting.global.redis.RedisKeys;
import com.bantting.global.storage.ObjectStorage;
import com.bantting.member.service.MemberQueryService;
import com.bantting.post.dto.ImageResponse;
import com.bantting.post.dto.ImageUploadRequest;
import com.bantting.post.dto.ImageUploadResponse;
import com.bantting.post.model.PostImage;
import com.bantting.post.repository.PostImageRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 글 사진 (POST-04).
 *
 * <pre>
 * 1) 앱: POST /uploads/post-images  → 서버가 키를 정하고 서명된 PUT 주소를 줌 (5분)
 *    서버는 "이 키는 이 회원이 올리는 중"을 Redis에 1시간 적어 둠
 * 2) 앱: 그 주소로 파일을 스토리지에 직접 PUT  → 서버는 파일 바이트를 만지지 않음
 * 3) 앱: 글쓰기/수정에 imageKeys 전달  → 서버가 (내 키인가, 파일이 정말 있나, 크기·타입 맞나) 확인 후 post_image에 기록
 * 4) 글에 안 붙고 1시간 지난 파일은 정리 배치가 지움
 * </pre>
 * 버킷은 비공개이고 읽기도 서명 URL로만 함 — 키를 추측해 남의 사진을 긁어갈 수 없음.
 */
@Service
@RequiredArgsConstructor
public class PostImageService {

    public static final int MAX_IMAGES = 5;
    static final long MAX_BYTES = 10L * 1024 * 1024;
    static final Duration UPLOAD_URL_TTL = Duration.ofMinutes(5);
    static final Duration PENDING_TTL = Duration.ofHours(1);
    static final int UPLOADS_PER_HOUR = 30;
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy/MM").withZone(ZoneOffset.UTC);

    private final PostImageRepository imageRepository;
    private final MemberQueryService memberQueryService;
    private final ObjectStorage storage;
    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final Clock clock;

    public ImageUploadResponse prepareUpload(Long memberId, ImageUploadRequest request) {
        memberQueryService.requireCanAct(memberId);
        String rateKey = keys.of("upload", "post-image", "rate", memberId.toString());
        Long count = redis.opsForValue().increment(rateKey);
        if (count != null && count == 1) {
            redis.expire(rateKey, Duration.ofHours(1));
        }
        if (count != null && count > UPLOADS_PER_HOUR) {
            throw new BusinessException(ErrorCode.POST_IMAGE_RATE_LIMITED);
        }

        Instant now = clock.instant();
        String ext = switch (request.contentType()) {
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "jpg";
        };
        String key = "posts/" + MONTH.format(now) + "/" + UuidV7.generate(clock) + "." + ext;
        Pending pending = new Pending(memberId, request.contentType(), request.width(), request.height());
        redis.opsForValue().set(pendingKey(key), pending.encode(), PENDING_TTL);
        redis.opsForZSet().add(pendingIndex(), key, now.plus(PENDING_TTL).toEpochMilli());

        Instant expiresAt = now.plus(UPLOAD_URL_TTL);
        return new ImageUploadResponse(key, storage.uploadUrl(key, request.contentType(), UPLOAD_URL_TTL).toString(), expiresAt);
    }

    /** 새 글에 사진을 붙임. 글쓰기 트랜잭션 안에서 부름. */
    public void attach(Long memberId, Long postId, @Nullable List<String> imageKeys) {
        if (imageKeys == null || imageKeys.isEmpty()) {
            return;
        }
        replace(memberId, postId, imageKeys);
    }

    /**
     * 수정: 요청 목록이 곧 최종 상태. 이미 붙어 있던 건 순서만 바꾸고, 빠진 건 지우고(30일 뒤 파일 삭제), 새 건 확인 후 붙임.
     */
    public void replace(Long memberId, Long postId, List<String> imageKeys) {
        if (imageKeys.size() > MAX_IMAGES) {
            throw new BusinessException(ErrorCode.POST_IMAGE_TOO_MANY);
        }
        if (new HashSet<>(imageKeys).size() != imageKeys.size()) {
            throw new BusinessException(ErrorCode.POST_IMAGE_INVALID);
        }
        Instant now = clock.instant();
        Map<String, PostImage> existing = imageRepository.findByPostIdAndDeletedAtIsNullOrderBySortOrder(postId).stream()
                .collect(Collectors.toMap(PostImage::getObjectKey, Function.identity()));

        // 새 키는 먼저 전부 확인함 — 중간에 실패하면 트랜잭션이 통째로 되돌아가지만, Redis 정리는 확인이 다 끝난 뒤에만
        Map<String, Pending> fresh = new HashMap<>();
        for (String key : imageKeys) {
            if (!existing.containsKey(key)) {
                fresh.put(key, verifyPending(memberId, key));
            }
        }

        for (int order = 0; order < imageKeys.size(); order++) {
            String key = imageKeys.get(order);
            PostImage current = existing.remove(key);
            if (current != null) {
                current.reorder(order, now);
            } else {
                Pending p = fresh.get(key);
                imageRepository.save(PostImage.of(postId, key, p.width(), p.height(), order, now));
            }
        }
        existing.values().forEach(image -> image.delete(now));

        fresh.keySet().forEach(key -> {
            redis.delete(pendingKey(key));
            redis.opsForZSet().remove(pendingIndex(), key);
        });
    }

    public List<ImageResponse> images(Long postId) {
        return imageRepository.findByPostIdAndDeletedAtIsNullOrderBySortOrder(postId).stream().map(this::toResponse).toList();
    }

    public Map<Long, ImageResponse> thumbnails(Collection<Long> postIds) {
        if (postIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, ImageResponse> result = new HashMap<>();
        for (PostImage image : imageRepository.findThumbnails(postIds)) {
            result.putIfAbsent(image.getPostId(), toResponse(image));
        }
        return result;
    }

    /** 정리 배치용: 글에 안 붙고 만료된 업로드 키 */
    List<String> expiredPendingKeys(int limit) {
        var range = redis.opsForZSet().rangeByScore(pendingIndex(), 0, clock.instant().toEpochMilli(), 0, limit);
        return range == null ? List.of() : new ArrayList<>(range);
    }

    void forgetPending(String key) {
        redis.opsForZSet().remove(pendingIndex(), key);
    }

    private Pending verifyPending(Long memberId, String key) {
        String raw = redis.opsForValue().get(pendingKey(key));
        Pending pending = raw == null ? null : Pending.decode(raw);
        if (pending == null || !pending.memberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.POST_IMAGE_INVALID);
        }
        // 서명 URL은 Content-Type을 묶지만 크기는 못 묶음 → 올라온 파일을 직접 확인
        ObjectStorage.ObjectInfo info = storage.head(key).orElseThrow(() -> new BusinessException(ErrorCode.POST_IMAGE_INVALID));
        if (info.size() <= 0 || info.size() > MAX_BYTES || !info.contentType().startsWith(pending.contentType())) {
            throw new BusinessException(ErrorCode.POST_IMAGE_INVALID);
        }
        return pending;
    }

    private ImageResponse toResponse(PostImage image) {
        return new ImageResponse(image.getObjectKey(), storage.readUrl(image.getObjectKey()).toString(),
                image.getWidth(), image.getHeight());
    }

    private String pendingKey(String key) {
        return keys.of("upload", "post-image", "pending", key);
    }

    private String pendingIndex() {
        return keys.of("upload", "post-image", "pending-index");
    }

    record Pending(Long memberId, String contentType, int width, int height) {
        String encode() {
            return memberId + "|" + contentType + "|" + width + "|" + height;
        }

        static @Nullable Pending decode(String raw) {
            String[] parts = raw.split("\\|");
            if (parts.length != 4) {
                return null;
            }
            return new Pending(Long.valueOf(parts[0]), parts[1], Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        }
    }
}
