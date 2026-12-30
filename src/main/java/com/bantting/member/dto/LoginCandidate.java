package com.bantting.member.dto;

import com.bantting.member.model.Member;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * 로그인 판단에 필요한 최소 정보. auth 기능이 비밀번호를 대조함.
 * 해시가 이 DTO 밖(응답, 로그)으로 나가지 않게 toString에서 가림.
 */
public record LoginCandidate(
        Long memberId,
        UUID publicId,
        String role,
        @Nullable String passwordHash,
        boolean locked,
        boolean banned,
        boolean twoFactorEnabled) {

    public static LoginCandidate of(Member member, Instant now) {
        return new LoginCandidate(
                member.getId(),
                member.getPublicId(),
                member.getRole().name(),
                member.getPasswordHash(),
                member.isLocked(now),
                member.isBanned(),
                member.isTwoFactorEnabled());
    }

    @Override
    public String toString() {
        return "LoginCandidate[memberId=%d, locked=%s, banned=%s]".formatted(memberId, locked, banned);
    }
}
