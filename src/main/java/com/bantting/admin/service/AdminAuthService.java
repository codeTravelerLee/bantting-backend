package com.bantting.admin.service;

import com.bantting.admin.model.AdminAuditLog;
import com.bantting.admin.repository.AdminAuditLogRepository;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.json.JsonCodec;
import com.bantting.global.security.otp.OtpVerifier;
import com.bantting.global.web.OffsetPage;
import com.bantting.member.service.MemberQueryService;
import java.time.Clock;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 2단계 인증(TOTP)과 감사 로그 */
@Service
@RequiredArgsConstructor
public class AdminAuthService {

    private final MemberQueryService memberQueryService;
    private final OtpVerifier otpVerifier;
    private final AdminAuditLogRepository auditRepository;
    private final JsonCodec json;
    private final Clock clock;

    /**
     * 관리자 화면 진입 OTP. 시크릿은 회원 2단계 인증과 같은 것을 씀 — 관리자·모더레이터는
     * 설정 > 보안에서 2단계 인증을 먼저 켜야 함 (켜기 전엔 관리자 화면에 못 들어옴).
     */
    public void verify(Long memberId, String code) {
        byte[] enc = memberQueryService.getTwoFactorSecret(memberId);
        if (enc == null) {
            throw new BusinessException(ErrorCode.ADMIN_TOTP_REQUIRED, "설정 > 보안에서 2단계 인증을 먼저 켜 주세요.");
        }
        if (!otpVerifier.verify(memberId, enc, code)) {
            throw new BusinessException(ErrorCode.ADMIN_TOTP_INVALID);
        }
    }

    /** 감사 로그는 업무 트랜잭션과 분리해 남김 — 실패한 시도도 기록되도록 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void audit(Long actorId, String action, String targetType, Long targetId, @Nullable Map<String, Object> detail, String ip) {
        auditRepository.save(AdminAuditLog.of(actorId, action, targetType, targetId, detail == null ? null : json.write(detail), ip, clock.instant()));
    }

    @Transactional(readOnly = true)
    public OffsetPage<Map<String, Object>> auditLogs(int page) {
        return OffsetPage.of(auditRepository.findAllByOrderByIdDesc(PageRequest.of(page, 50)).map(l -> Map.<String, Object>of(
                "id", l.getId(), "actorId", l.getActorId(), "action", l.getAction(), "targetType", l.getTargetType(),
                "targetId", l.getTargetId(), "ip", l.getIp(), "createdAt", l.getCreatedAt())));
    }
}
