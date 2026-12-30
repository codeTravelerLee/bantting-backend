package com.bantting.member.dto;

import com.bantting.global.security.SocialProvider;
import java.util.List;

/** 프론트가 "재인증을 비밀번호로 받을지 소셜로 받을지", "해제 버튼을 보여줄지" 정하는 데 씀. */
public record LoginMethodsResponse(boolean hasPassword, List<SocialProvider> linkedProviders) {}
