package com.bantting.notification.model;

/**
 * 알림 종류 (NT-02~04). email=true인 것은 인앱 알림과 함께 메일도 보냄:
 * 보안·제재·탈퇴, 마감 후 송금 요청, 신고 처리 결과.
 */
public enum NotificationType {
    POST_JOINED(false),
    POST_LEFT(false),
    PAYMENT_REQUESTED(true),
    PAYMENT_SENT(false),
    PAYMENT_CONFIRMED(false),
    PAYMENT_NOT_RECEIVED(false),
    PAYMENT_OVERDUE(false),
    PARTICIPANT_REMOVED(false),
    RECONFIRM_REQUESTED(false),
    RECONFIRM_EXPIRED(false),
    POST_CANCELLED(false),
    POST_COMPLETED(false),
    REVIEW_RECEIVED(false),
    REPORT_RESOLVED(true),
    SANCTIONED(true);

    private final boolean email;

    NotificationType(boolean email) {
        this.email = email;
    }

    public boolean sendsEmail() {
        return email;
    }
}
