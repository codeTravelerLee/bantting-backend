package com.bantting.global.security;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * 세션에 저장되는 로그인 사용자. Redis 세션에 직렬화되므로 작게 유지하고, 필드를 바꾸면 기존 세션이
 * 역직렬화에 실패해 로그아웃된다는 점을 기억함 (배포 공지 또는 serialVersionUID 유지).
 * 닉네임처럼 바뀌는 값은 넣지 않음 — 필요하면 DB에서 읽음.
 *
 * <p>{@link #getName()}이 Spring Session의 "사용자별 세션 인덱스" 키가 됨 → 기기 목록, 원격 로그아웃.
 */
public record MemberPrincipal(Long memberId, UUID publicId, String role) implements AuthenticatedPrincipal, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Override
    public String getName() {
        return publicId.toString();
    }

    public List<GrantedAuthority> authorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
