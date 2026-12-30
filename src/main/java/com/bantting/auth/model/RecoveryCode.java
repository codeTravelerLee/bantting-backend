package com.bantting.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** 2단계 인증 복구 코드 한 개. 원문은 저장하지 않음. 한 번 쓰면 끝. */
@Getter
@Entity
@Table(name = "member_recovery_code")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecoveryCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "code_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String codeHash;

    @Column(name = "used_at")
    private @Nullable Instant usedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static RecoveryCode of(Long memberId, String codeHash, Instant now) {
        RecoveryCode c = new RecoveryCode();
        c.memberId = memberId;
        c.codeHash = codeHash;
        c.createdAt = now;
        return c;
    }

    public void use(Instant now) {
        this.usedAt = now;
    }
}
