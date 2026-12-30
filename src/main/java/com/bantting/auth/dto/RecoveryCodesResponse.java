package com.bantting.auth.dto;

import java.util.List;

/** 원문은 이 응답에서 한 번만 보여줌. 서버엔 해시만 남음. */
public record RecoveryCodesResponse(List<String> codes) {}
