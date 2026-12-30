package com.bantting.member.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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
 * 회원 = 학교 메일 하나 (AU-01). 학교·캠퍼스는 다른 기능(school)의 엔티티라 ID로만 참조함.
 * 상태를 바꾸는 규칙은 setter 대신 이 클래스의 메서드로만 표현함.
 */
@Getter
@Entity
@Table(name = "member")
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

    /** 학기마다 재인증 (AU-20) */
    public static final Duration REVERIFY_INTERVAL = Duration.ofDays(183);

    /** 연속 실패 5회 → 15분 잠금 (AU-08) */
    public static final int LOGIN_FAILURE_THRESHOLD = 5;

    public static final Duration LOGIN_LOCK_DURATION = Duration.ofMinutes(15);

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

    @Column(name = "school_email", length = 254)
    private @Nullable String schoolEmail;

    /** 중복 가입 판정 키. skku.edu와 g.skku.edu의 같은 아이디는 같은 키임 (ADR 0003). */
    @Column(name = "school_account_key", length = 100)
    private @Nullable String schoolAccountKey;

    @Column(name = "password_hash")
    private @Nullable String passwordHash;

    @Column(nullable = false, length = 12)
    private String nickname;

    @Column(name = "nickname_changed_at")
    private @Nullable Instant nicknameChangedAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private @Nullable Gender gender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberStatus status;

    @Column(name = "school_verified_at")
    private @Nullable Instant schoolVerifiedAt;

    @Column(name = "reverify_due_at")
    private @Nullable Instant reverifyDueAt;

    /** 2단계 인증(인증 앱 OTP) 시크릿. AES-GCM 암호문. 관리자 화면 진입에도 같은 것을 씀 (AU-18) */
    @Column(name = "totp_secret_enc")
    private byte @Nullable [] totpSecretEnc;

    /** 2단계 인증을 켠 시각. null이면 꺼짐 */
    @Column(name = "totp_enabled_at")
    private @Nullable Instant totpEnabledAt;

    @Column(name = "failed_login_count", nullable = false)
    private int failedLoginCount;

    @Column(name = "locked_until")
    private @Nullable Instant lockedUntil;

    @Column(name = "last_login_at")
    private @Nullable Instant lastLoginAt;

    @Column(name = "suspended_until")
    private @Nullable Instant suspendedUntil;

    @Column(name = "withdrawn_at")
    private @Nullable Instant withdrawnAt;

    @Column(name = "deleted_at")
    private @Nullable Instant deletedAt;

    /** 메일 인증을 마친 사람만 가입하므로 처음부터 ACTIVE임. 소셜로만 가입하면 비밀번호가 없음. */
    public static Member signUp(
            UUID publicId,
            Long schoolId,
            Long campusId,
            String schoolEmail,
            String schoolAccountKey,
            @Nullable String passwordHash,
            String nickname,
            @Nullable Gender gender,
            Instant now) {
        Member member = new Member();
        member.publicId = publicId;
        member.schoolId = schoolId;
        member.campusId = campusId;
        member.schoolEmail = schoolEmail;
        member.schoolAccountKey = schoolAccountKey;
        member.passwordHash = passwordHash;
        member.nickname = nickname;
        member.gender = gender;
        member.role = MemberRole.USER;
        member.status = MemberStatus.ACTIVE;
        member.schoolVerifiedAt = now;
        member.reverifyDueAt = now.plus(REVERIFY_INTERVAL);
        return member;
    }

    /** 기간 정지 중인지. 정지 기간이 지나면 상태값과 상관없이 풀린 것으로 봄 (해제 배치가 늦어도 안전). */
    public boolean isSuspended(Instant now) {
        return status == MemberStatus.BANNED || (suspendedUntil != null && suspendedUntil.isAfter(now));
    }

    public boolean canChangeNickname(Instant now) {
        return nicknameChangedAt == null || nicknameChangedAt.plus(Duration.ofDays(30)).isBefore(now);
    }

    public void changeNickname(String nickname, Instant now) {
        this.nickname = nickname;
        this.nicknameChangedAt = now;
    }

    public void enableTwoFactor(byte[] encryptedSecret, Instant now) {
        this.totpSecretEnc = encryptedSecret;
        this.totpEnabledAt = now;
    }

    public void disableTwoFactor() {
        this.totpSecretEnc = null;
        this.totpEnabledAt = null;
    }

    public boolean isTwoFactorEnabled() {
        return totpEnabledAt != null && totpSecretEnc != null;
    }

    public void changeCampus(Long campusId) {
        this.campusId = campusId;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    public void reverify(Instant now) {
        this.schoolVerifiedAt = now;
        this.reverifyDueAt = now.plus(REVERIFY_INTERVAL);
    }

    public void suspendUntil(Instant until) {
        this.status = MemberStatus.SUSPENDED;
        this.suspendedUntil = until;
    }

    public void ban() {
        this.status = MemberStatus.BANNED;
        this.suspendedUntil = null;
    }

    public void liftSanction() {
        this.status = MemberStatus.ACTIVE;
        this.suspendedUntil = null;
    }

    /**
     * 탈퇴: 개인정보를 지우고 행은 남김(글·채팅·후기의 외래키 때문). 메일·계정 키를 비워 유니크 키에서 빠지게 하고,
     * 닉네임은 학교 안에서 유일해야 하니 ID 기반 자리표시자로 바꿈.
     */
    public void withdraw(Instant now) {
        this.schoolEmail = null;
        this.schoolAccountKey = null;
        this.passwordHash = null;
        this.totpSecretEnc = null;
        this.totpEnabledAt = null;
        this.nickname = "탈퇴" + Long.toString(id, 36);
        this.gender = null;
        this.status = MemberStatus.WITHDRAWN;
        this.withdrawnAt = now;
        this.deletedAt = now;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /** 영구 정지만 로그인을 막음. 기간 정지(SUSPENDED)는 로그인은 되고 글쓰기·참여가 막힘 (TR-07). */
    public boolean isBanned() {
        return status == MemberStatus.BANNED;
    }

    public boolean isReverifyRequired(Instant now) {
        return reverifyDueAt != null && !reverifyDueAt.isAfter(now);
    }
}
