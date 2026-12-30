package com.bantting.notification.service;

import com.bantting.global.config.AfterCommit;
import com.bantting.global.json.JsonCodec;
import com.bantting.global.mail.AppMailer;
import com.bantting.global.realtime.RealtimePublisher;
import com.bantting.global.web.CursorPage;
import com.bantting.global.web.Cursors;
import com.bantting.member.service.MemberQueryService;
import com.bantting.notification.dto.Notice;
import com.bantting.notification.dto.NotificationResponse;
import com.bantting.notification.dto.NotificationSettingResponse;
import com.bantting.notification.dto.UnreadCountResponse;
import com.bantting.notification.model.Notification;
import com.bantting.notification.model.NotificationSetting;
import com.bantting.notification.model.NotificationType;
import com.bantting.notification.repository.NotificationRepository;
import com.bantting.notification.repository.NotificationSettingRepository;
import java.time.Clock;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

/**
 * 인앱 알림함 + 실시간(/user/queue/notifications) + 중요한 건 메일 (NT-02~04).
 * 웹 푸시는 출시 후 (NT-03).
 */
@Service
public class NotificationService {

    /** 끌 수 없는 알림 */
    static final Set<NotificationType> LOCKED = EnumSet.of(NotificationType.SANCTIONED, NotificationType.REPORT_RESOLVED,
            NotificationType.PAYMENT_REQUESTED, NotificationType.PAYMENT_NOT_RECEIVED);

    private final NotificationRepository repository;
    private final NotificationSettingRepository settingRepository;
    private final MemberQueryService memberQueryService;
    private final RealtimePublisher realtime;
    private final AppMailer mailer;
    private final JsonCodec json;
    private final Clock clock;
    private final String baseUrl;

    public NotificationService(
            NotificationRepository repository, NotificationSettingRepository settingRepository,
            MemberQueryService memberQueryService, RealtimePublisher realtime, AppMailer mailer, JsonCodec json, Clock clock,
            @Value("${bantting.public-base-url:http://localhost:5173}") String baseUrl) {
        this.repository = repository;
        this.settingRepository = settingRepository;
        this.memberQueryService = memberQueryService;
        this.realtime = realtime;
        this.mailer = mailer;
        this.json = json;
        this.clock = clock;
        this.baseUrl = baseUrl;
    }

    @Transactional
    public void notify(Notice notice) {
        if (notice.recipientIds().isEmpty()) {
            return;
        }
        Map<Long, String> emails = notice.type().sendsEmail() ? memberQueryService.getEmails(notice.recipientIds()) : Map.of();
        for (Long memberId : notice.recipientIds().stream().distinct().toList()) {
            if (!isEnabled(memberId, notice.type())) {
                continue;
            }
            Map<String, Object> payload = new HashMap<>();
            payload.put("message", notice.message());
            if (notice.link() != null) {
                payload.put("link", notice.link());
            }
            Notification saved = repository.save(Notification.of(memberId, notice.type(), json.write(payload), clock.instant()));
            NotificationResponse response = toResponse(saved);
            UUID publicId = memberQueryService.getPublicId(memberId);
            String email = emails.get(memberId);
            AfterCommit.run(() -> {
                realtime.toUser(publicId.toString(), "/queue/notifications", response);
                if (email != null) {
                    mailer.send(email, "[반띵] " + notice.message(), "notification",
                            Map.of("message", notice.message(), "link", notice.link() == null ? baseUrl : baseUrl + notice.link()));
                }
            });
        }
    }

    @Transactional(readOnly = true)
    public CursorPage<NotificationResponse> list(Long memberId, @Nullable String cursor, int size) {
        long before = Cursors.decodeLongs(cursor, 1, Long.MAX_VALUE)[0];
        return CursorPage.of(repository.findPage(memberId, before, Limit.of(size + 1)), size, this::toResponse,
                n -> Cursors.encode(n.getId()));
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unread(Long memberId) {
        return new UnreadCountResponse(repository.countByMemberIdAndReadAtIsNull(memberId));
    }

    @Transactional
    public void markRead(Long memberId, Long notificationId) {
        repository.findById(notificationId).filter(n -> n.getMemberId().equals(memberId))
                .ifPresent(n -> n.markRead(clock.instant()));
    }

    @Transactional
    public void markAllRead(Long memberId) {
        repository.markAllRead(memberId, clock.instant());
    }

    @Transactional(readOnly = true)
    public List<NotificationSettingResponse> settings(Long memberId) {
        Map<NotificationType, Boolean> stored = settingRepository.findByIdMemberId(memberId).stream()
                .collect(Collectors.toMap(s -> s.getId().type(), NotificationSetting::isEnabled));
        return Arrays.stream(NotificationType.values())
                .map(t -> new NotificationSettingResponse(t, LOCKED.contains(t) || stored.getOrDefault(t, true), LOCKED.contains(t)))
                .toList();
    }

    @Transactional
    public void changeSetting(Long memberId, NotificationType type, boolean enabled) {
        if (LOCKED.contains(type)) {
            return;
        }
        settingRepository.findById(new NotificationSetting.Key(memberId, type))
                .ifPresentOrElse(s -> s.change(enabled, clock.instant()),
                        () -> settingRepository.save(NotificationSetting.of(memberId, type, enabled, clock.instant())));
    }

    private boolean isEnabled(Long memberId, NotificationType type) {
        return LOCKED.contains(type) || settingRepository.findById(new NotificationSetting.Key(memberId, type))
                .map(NotificationSetting::isEnabled).orElse(true);
    }

    private NotificationResponse toResponse(Notification n) {
        Map<String, String> payload = json.read(n.getPayload(), new TypeReference<Map<String, String>>() {});
        return new NotificationResponse(n.getId(), n.getType(), payload.getOrDefault("message", ""), payload.get("link"),
                n.getReadAt() != null, n.getCreatedAt());
    }
}
