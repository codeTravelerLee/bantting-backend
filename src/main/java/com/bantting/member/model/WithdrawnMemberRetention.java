package com.bantting.member.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * 탈퇴 후 1년 보관 (BE-18, 가입 때 동의). 먹튀 신고 대응과 제재 회피 재가입 방지용 최소 정보만.
 * 보관 기간이 지나면 배치가 지움.
 */
@Getter
@Entity
@Table(name = "withdrawn_member_retention")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WithdrawnMemberRetention extends BaseTimeEntity {

    public static final Duration RETENTION = Duration.ofDays(365);
    public static final Duration REJOIN_WAIT = Duration.ofDays(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "former_member_id", nullable = false)
    private Long formerMemberId;

    @Column(name = "school_id")
    private @Nullable Long schoolId;

    @Column(name = "school_email", nullable = false, length = 254)
    private String schoolEmail;

    @Column(name = "school_account_key", length = 100)
    private @Nullable String schoolAccountKey;

    @Column(nullable = false, length = 12)
    private String nickname;

    @Column(name = "sanction_summary", columnDefinition = "json")
    private @Nullable String sanctionSummary;

    @Column(name = "is_rejoin_blocked", nullable = false)
    private boolean rejoinBlocked;

    @Column(name = "rejoin_allowed_at", nullable = false)
    private Instant rejoinAllowedAt;

    @Column(name = "retained_until", nullable = false)
    private Instant retainedUntil;

    public static WithdrawnMemberRetention of(
            Member member, String email, String accountKey, @Nullable String sanctionSummary, boolean rejoinBlocked, Instant now) {
        WithdrawnMemberRetention r = new WithdrawnMemberRetention();
        r.formerMemberId = member.getId();
        r.schoolId = member.getSchoolId();
        r.schoolEmail = email;
        r.schoolAccountKey = accountKey;
        r.nickname = member.getNickname();
        r.sanctionSummary = sanctionSummary;
        r.rejoinBlocked = rejoinBlocked;
        r.rejoinAllowedAt = now.plus(REJOIN_WAIT);
        r.retainedUntil = now.plus(RETENTION);
        return r;
    }

    public boolean blocksRejoin(Instant now) {
        return rejoinBlocked || rejoinAllowedAt.isAfter(now);
    }
}
