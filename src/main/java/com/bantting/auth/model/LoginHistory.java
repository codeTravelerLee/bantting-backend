package com.bantting.auth.model;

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
 * 로그인 기록 (보안 사고 조사, "내 계정에 누가 들어왔나"). 추가만 하고 고치지 않음 → updated_at 없음.
 * 시도한 메일 주소는 남기지 않음: 존재하지 않는 계정이면 member_id가 비고, 개인정보를 쌓지 않으려고.
 */
@Getter
@Entity
@Table(name = "login_history")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoginHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id")
    private @Nullable Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoginMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoginResult result;

    @Column(nullable = false, length = 45)
    private String ip;

    @Column(name = "user_agent", length = 500)
    private @Nullable String userAgent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static LoginHistory of(
            @Nullable Long memberId,
            LoginMethod method,
            LoginResult result,
            String ip,
            @Nullable String userAgent,
            Instant now) {
        LoginHistory history = new LoginHistory();
        history.memberId = memberId;
        history.method = method;
        history.result = result;
        history.ip = ip;
        history.userAgent = userAgent == null || userAgent.length() <= 500 ? userAgent : userAgent.substring(0, 500);
        history.createdAt = now;
        return history;
    }
}
