package com.bantting.moderation.model;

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

@Getter
@Entity
@Table(name = "sanction")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Sanction extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SanctionType type;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "report_id")
    private @Nullable Long reportId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at")
    private @Nullable Instant endsAt;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "revoked_at")
    private @Nullable Instant revokedAt;

    public static Sanction issue(Long memberId, SanctionType type, String reason, @Nullable Long reportId, Long createdBy, Instant now) {
        Sanction s = new Sanction();
        s.memberId = memberId;
        s.type = type;
        s.reason = reason;
        s.reportId = reportId;
        s.startsAt = now;
        s.endsAt = type.duration() == null ? null : now.plus(type.duration());
        s.createdBy = createdBy;
        return s;
    }

    public void revoke(Instant now) {
        this.revokedAt = now;
    }

    public boolean isActiveAt(Instant now) {
        return revokedAt == null && (type == SanctionType.BAN || (endsAt != null && endsAt.isAfter(now)));
    }
}
