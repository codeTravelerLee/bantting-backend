package com.bantting.member.dto;

import java.util.UUID;

/** 가입 직후 바로 로그인시키는 데 필요한 값 + 응답. */
public record RegisteredMember(Long memberId, UUID publicId, String role, MemberResponse response) {}
