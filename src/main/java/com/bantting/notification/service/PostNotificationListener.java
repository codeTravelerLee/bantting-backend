package com.bantting.notification.service;

import com.bantting.notification.dto.Notice;
import com.bantting.notification.model.NotificationType;
import com.bantting.post.event.PostActivityEvent;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/** 글에서 일어난 일 → 받을 사람에게 알림. 커밋 후 새 트랜잭션 (원래 작업이 롤백되면 알림도 없음). */
@Component
@RequiredArgsConstructor
public class PostNotificationListener {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("M월 d일 HH:mm").withZone(ZoneId.of("Asia/Seoul"));

    private final NotificationService notificationService;

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(PostActivityEvent e) {
        String t = "‘" + e.title() + "’";
        String link = "/posts/" + e.postPublicId();
        Notice notice = switch (e.type()) {
            case JOINED -> new Notice(NotificationType.POST_JOINED, e.recipientIds(), t + "에 새 참여자가 있어요.", link);
            case LEFT -> new Notice(NotificationType.POST_LEFT, e.recipientIds(), t + "에서 참여자가 나갔어요.", link);
            case CLOSED -> new Notice(NotificationType.PAYMENT_REQUESTED, e.recipientIds(), e.dueAt() == null
                    ? t + " 모집이 마감됐어요."
                    : t + " 마감! " + TIME.format(e.dueAt()) + "까지 방장에게 송금해 주세요.", link);
            case PAYMENT_SENT -> new Notice(NotificationType.PAYMENT_SENT, e.recipientIds(), t + "에 송금했다는 표시가 왔어요. 입금을 확인해 주세요.", link);
            case PAYMENT_CONFIRMED -> new Notice(NotificationType.PAYMENT_CONFIRMED, e.recipientIds(), t + " 방장이 입금을 확인했어요.", link);
            case PAYMENT_NOT_RECEIVED -> new Notice(NotificationType.PAYMENT_NOT_RECEIVED, e.recipientIds(),
                    t + " 방장이 아직 입금을 찾지 못했어요. 송금 내역을 확인하고 다시 보내 주세요.", link);
            case PARTICIPANT_REMOVED -> new Notice(NotificationType.PARTICIPANT_REMOVED, e.recipientIds(), t + "에서 방장이 참여를 취소했어요.", link);
            case EDITED_NEEDS_RECONFIRM -> new Notice(NotificationType.RECONFIRM_REQUESTED, e.recipientIds(),
                    t + " 조건이 바뀌었어요. " + TIME.format(e.dueAt()) + "까지 확인하지 않으면 자동으로 빠져요.", link);
            case RECONFIRM_EXPIRED -> new Notice(NotificationType.RECONFIRM_EXPIRED, e.recipientIds(), t + " 변경된 조건에 응답이 없어 참여가 취소됐어요.", link);
            case CANCELLED -> new Notice(NotificationType.POST_CANCELLED, e.recipientIds(), t + " 반띵이 취소됐어요.", link);
            case COMPLETED -> new Notice(NotificationType.POST_COMPLETED, e.recipientIds(), t + " 반띵 완료! 후기를 남겨 주세요.", link);
            case PAYMENT_OVERDUE -> new Notice(NotificationType.PAYMENT_OVERDUE, e.recipientIds(), t + " 입금 기한이 지났어요.", link);
        };
        notificationService.notify(notice);
    }
}
