package com.bantting.post.model;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/**
 * 반띵 글. 네 카테고리가 공통 필드를 공유하고 카테고리별 필드는 JOINED 상속으로 별도 테이블에 둠 (DB-03).
 * 상태 흐름: OPEN(모집) → CLOSED(마감·입금 확인) → DONE(완료). 어느 단계에서든 CANCELLED.
 * 집계(participant_count 등)는 참여 시 비관적 락을 잡은 상태에서만 바꿈.
 */
@Getter
@Entity
@Table(name = "post")
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "category", discriminatorType = DiscriminatorType.STRING, length = 20)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class Post extends BaseTimeEntity {

    public static final Duration MAX_RECRUIT = Duration.ofDays(14);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "public_id", nullable = false, updatable = false, columnDefinition = "BINARY(16)")
    private UUID publicId;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    @Column(name = "campus_id", nullable = false)
    private Long campusId;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, insertable = false, updatable = false, length = 20)
    private PostCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostStatus status;

    @Column(nullable = false, length = 40)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Embedded
    private Place place;

    @Column(name = "deadline_at", nullable = false)
    private Instant deadlineAt;

    @Column(name = "payment_due_minutes")
    private @Nullable Integer paymentDueMinutes;

    @Column(name = "participant_count", nullable = false)
    private int participantCount;

    @Column(name = "current_amount", nullable = false)
    private long currentAmount;

    @Column(name = "current_quantity", nullable = false)
    private int currentQuantity;

    @Column(name = "hidden_at")
    private @Nullable Instant hiddenAt;

    @Column(name = "closed_at")
    private @Nullable Instant closedAt;

    @Column(name = "done_at")
    private @Nullable Instant doneAt;

    @Column(name = "cancelled_at")
    private @Nullable Instant cancelledAt;

    @Version
    private long version;

    @Column(name = "deleted_at")
    private @Nullable Instant deletedAt;

    protected void init(
            UUID publicId, Long schoolId, Long campusId, Long authorId, String title, String body, Place place,
            Instant deadlineAt, @Nullable Integer paymentDueMinutes) {
        this.publicId = publicId;
        this.schoolId = schoolId;
        this.campusId = campusId;
        this.authorId = authorId;
        this.status = PostStatus.OPEN;
        this.title = title;
        this.body = body;
        this.place = place;
        this.deadlineAt = deadlineAt;
        this.paymentDueMinutes = paymentDueMinutes;
    }

    // ---- 카테고리마다 다른 규칙 ----

    /** 돈을 모으는 반띵인지 (한끼는 각자 계산) */
    public abstract boolean collectsPayment();

    /** 방장 포함 최대 인원. 제한 없으면 null */
    public abstract @Nullable Integer capacity();

    /** 입금 기한 허용 범위 (TR-04): 배달 10분~3시간, 그 외 1시간~7일 */
    public Duration minPaymentDue() {
        return Duration.ofHours(1);
    }

    public Duration maxPaymentDue() {
        return Duration.ofDays(7);
    }

    // ---- 상태 전이 ----

    public boolean isHost(Long memberId) {
        return authorId.equals(memberId);
    }

    public boolean isOpenAt(Instant now) {
        return status == PostStatus.OPEN && deadlineAt.isAfter(now);
    }

    public void requireOpen(Instant now) {
        if (!isOpenAt(now)) {
            throw new BusinessException(ErrorCode.POST_NOT_OPEN);
        }
    }

    public void requireHost(Long memberId) {
        if (!isHost(memberId)) {
            throw new BusinessException(ErrorCode.POST_HOST_ONLY);
        }
    }

    public void requireStatus(PostStatus expected) {
        if (status != expected) {
            throw new BusinessException(ErrorCode.POST_INVALID_STATE);
        }
    }

    public boolean isFull() {
        Integer cap = capacity();
        return cap != null && participantCount >= cap;
    }

    public void addParticipant(long amount, int quantity) {
        if (isFull()) {
            throw new BusinessException(ErrorCode.POST_FULL);
        }
        participantCount++;
        currentAmount += amount;
        currentQuantity += quantity;
    }

    public void removeParticipant(long amount, int quantity) {
        participantCount = Math.max(0, participantCount - 1);
        currentAmount = Math.max(0, currentAmount - amount);
        currentQuantity = Math.max(0, currentQuantity - quantity);
    }

    public void changeContribution(long amountDelta, int quantityDelta) {
        currentAmount += amountDelta;
        currentQuantity += quantityDelta;
    }

    public void close(Instant now) {
        requireStatus(PostStatus.OPEN);
        this.status = PostStatus.CLOSED;
        this.closedAt = now;
    }

    public @Nullable Instant paymentDueAt() {
        return closedAt != null && paymentDueMinutes != null ? closedAt.plus(Duration.ofMinutes(paymentDueMinutes)) : null;
    }

    public void complete(Instant now) {
        requireStatus(PostStatus.CLOSED);
        this.status = PostStatus.DONE;
        this.doneAt = now;
    }

    public void cancel(Instant now) {
        if (status == PostStatus.DONE || status == PostStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.POST_INVALID_STATE);
        }
        this.status = PostStatus.CANCELLED;
        this.cancelledAt = now;
    }

    public void hide(Instant now) {
        this.hiddenAt = now;
    }

    public void unhide() {
        this.hiddenAt = null;
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    public void delete(Instant now) {
        this.deletedAt = now;
    }

    /** 공통 필드 수정 (OPEN일 때만, 서비스에서 확인). */
    public void editCommon(String title, String body, Place place, Instant deadlineAt, @Nullable Integer paymentDueMinutes) {
        this.title = title;
        this.body = body;
        this.place = place;
        this.deadlineAt = deadlineAt;
        this.paymentDueMinutes = paymentDueMinutes;
    }
}
