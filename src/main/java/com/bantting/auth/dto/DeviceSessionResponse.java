package com.bantting.auth.dto;

import java.time.Instant;

/**
 * 로그인된 기기 하나. 세션 ID는 쿠키 값 그 자체(=비밀번호급)라 내보내지 않고 해시로 만든 핸들을 줌.
 *
 * @param current 지금 이 요청을 보낸 기기인지
 */
public record DeviceSessionResponse(
        String id, String userAgent, String ip, Instant loginAt, Instant lastAccessedAt, boolean current) {}
