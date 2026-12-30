package com.bantting.auth.dto;

import org.jspecify.annotations.Nullable;

/** 컨트롤러가 요청에서 뽑아 서비스에 넘기는 접속 정보. 서비스가 HttpServletRequest를 모르게 함. */
public record ClientInfo(String ip, @Nullable String userAgent) {}
