package com.bantting.post.model;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * 참여 한 건. (post, member)당 한 행 — 나갔다 다시 들어오면 같은 행을 다시 씀.
 * 입금 상태: UNPAID → SENT(참여자가 "보냈어요") → CONFIRMED(방장이 "받았어요").
 */
@Getter
@Entity
@Table(name = "participation")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Participation extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ParticipationRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ParticipationStatus status;

    private @Nullable Long amount;

    private @Nullable Integer quantity;

    @Column(name = "groupbuy_option_id")
    private @Nullable Long groupbuyOptionId;

    @Column(name = "owed_amount")
    private @Nullable Long owedAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_state", nullable = false, length = 10)
    private PaymentState paymentState;

    @Column(name = "sent_at")
    private @Nullable Instant sentAt;

    @Column(name = "confirmed_at")
    private @Nullable Instant confirmedAt;

    @Column(name = "reconfirm_due_at")
    private @Nullable Instant reconfirmDueAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "removed_reason", length = 30)
    private @Nullable RemovedReason removedReason;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private @Nullable Instant leftAt;

    public static Participation join(
            Long postId, Long memberId, ParticipationRole role, @Nullable Long amount, @Nullable Integer quantity,
            @Nullable Long optionId, Instant now) {
        Participation p = new Participation();
        p.postId = postId;
        p.memberId = memberId;
        p.role = role;
        p.rejoin(amount, quantity, optionId, now);
        return p;
    }

    public void rejoin(@Nullable Long amount, @Nullable Integer quantity, @Nullable Long optionId, Instant now) {
        this.status = ParticipationStatus.JOINED;
        this.amount = amount;
        this.quantity = quantity;
        this.groupbuyOptionId = optionId;
        this.paymentState = PaymentState.UNPAID;
        this.owedAmount = null;
        this.sentAt = null;
        this.confirmedAt = null;
        this.reconfirmDueAt = null;
        this.removedReason = null;
        this.joinedAt = now;
        this.leftAt = null;
    }

    public boolean isActive() {
        return status == ParticipationStatus.JOINED;
    }

    public boolean isHost() {
        return role == ParticipationRole.HOST;
    }

    public long amountOrZero() {
        return amount == null ? 0 : amount;
    }

    public int quantityOrZero() {
        return quantity == null ? 0 : quantity;
    }

    public void leave(Instant now) {
        this.status = ParticipationStatus.LEFT;
        this.leftAt = now;
        this.reconfirmDueAt = null;
    }

    public void remove(RemovedReason reason, Instant now) {
        this.status = ParticipationStatus.REMOVED;
        this.removedReason = reason;
        this.leftAt = now;
        this.reconfirmDueAt = null;
    }

    public void changeEntry(@Nullable Long amount, @Nullable Integer quantity, @Nullable Long optionId) {
        this.amount = amount;
        this.quantity = quantity;
        this.groupbuyOptionId = optionId;
    }

    /** 마감 시점 금액 스냅숏 (TR-03). 이후 글이 바뀌어도 낼 돈은 그대로. 방장은 자기 몫을 송금하지 않음. */
    public void snapshotOwed(long owed) {
        this.owedAmount = owed;
        if (isHost()) {
            this.paymentState = PaymentState.CONFIRMED;
        }
    }

    public void markSent(Instant now) {
        if (paymentState == PaymentState.CONFIRMED) {
            throw new BusinessException(ErrorCode.POST_INVALID_STATE);
        }
        this.paymentState = PaymentState.SENT;
        this.sentAt = now;
    }

    public void unmarkSent() {
        if (paymentState == PaymentState.SENT) {
            this.paymentState = PaymentState.UNPAID;
            this.sentAt = null;
        }
    }

    /**
     * 방장: "못 받았어요". 보냈다는 표시는 참여자의 자기 신고일 뿐이라(외부 송금 결과를 알 수 없음)
     * 방장이 통장에서 못 찾으면 송금 전으로 되돌림.
     */
    public void rejectSent() {
        if (paymentState != PaymentState.SENT) {
            throw new BusinessException(ErrorCode.POST_INVALID_STATE);
        }
        this.paymentState = PaymentState.UNPAID;
        this.sentAt = null;
    }

    public void confirmPayment(Instant now) {
        this.paymentState = PaymentState.CONFIRMED;
        this.confirmedAt = now;
    }

    public void unconfirmPayment() {
        if (paymentState == PaymentState.CONFIRMED && !isHost()) {
            this.paymentState = sentAt != null ? PaymentState.SENT : PaymentState.UNPAID;
            this.confirmedAt = null;
        }
    }

    public void requireReconfirm(Instant dueAt) {
        if (!isHost()) {
            this.reconfirmDueAt = dueAt;
        }
    }

    public void reconfirm() {
        this.reconfirmDueAt = null;
    }

    public boolean isReconfirmPending() {
        return reconfirmDueAt != null;
    }
}
