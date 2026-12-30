package com.bantting.auth.service;

import com.bantting.auth.dto.DeviceSessionResponse;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.id.Hashes;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.SessionAttributes;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

/**
 * 로그인된 기기 목록과 원격 로그아웃 (AU-16). Spring Session의 indexed 저장소는 세션마다
 * principal 이름을 인덱스로 남겨서, "이 사람의 세션 전부"를 Redis에서 바로 찾을 수 있음.
 */
@Service
public class DeviceSessionService {

    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public DeviceSessionService(FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.sessions = sessions;
    }

    public List<DeviceSessionResponse> list(MemberPrincipal principal, String currentSessionId) {
        return mine(principal).values().stream()
                .map(s -> toResponse(s, currentSessionId))
                .sorted(Comparator.comparing(DeviceSessionResponse::current)
                        .reversed()
                        .thenComparing(DeviceSessionResponse::lastAccessedAt, Comparator.reverseOrder()))
                .toList();
    }

    /** 핸들로 찾되 "내 세션 중에서만" 찾음. 남의 세션 핸들을 알아내도 지울 수 없음. */
    public void revoke(MemberPrincipal principal, String handle) {
        String sessionId = mine(principal).keySet().stream()
                .filter(id -> handle(id).equals(handle))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
        sessions.deleteById(sessionId);
    }

    public void revokeOthers(MemberPrincipal principal, String currentSessionId) {
        mine(principal).keySet().stream()
                .filter(id -> !id.equals(currentSessionId))
                .forEach(sessions::deleteById);
    }

    private Map<String, ? extends Session> mine(MemberPrincipal principal) {
        return sessions.findByPrincipalName(principal.getName());
    }

    private static DeviceSessionResponse toResponse(Session session, String currentSessionId) {
        Instant loginAt = session.getAttribute(SessionAttributes.LOGIN_AT);
        return new DeviceSessionResponse(
                handle(session.getId()),
                session.getAttributeOrDefault(SessionAttributes.USER_AGENT, "알 수 없음"),
                session.getAttributeOrDefault(SessionAttributes.IP, "-"),
                loginAt != null ? loginAt : session.getCreationTime(),
                session.getLastAccessedTime(),
                session.getId().equals(currentSessionId));
    }

    /** 세션 ID → 공개해도 되는 핸들. 단방향이라 핸들로 쿠키를 만들 수 없음. */
    static String handle(String sessionId) {
        return Hashes.shortSha256(sessionId);
    }
}
