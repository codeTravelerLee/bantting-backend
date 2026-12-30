package com.bantting.global.realtime;

import org.jspecify.annotations.Nullable;

/**
 * 파드 사이로 전달되는 실시간 메시지. 사용자는 아무 파드에 웹소켓으로 붙어 있을 수 있어서
 * Redis pub/sub으로 모든 파드에 뿌리고, 각 파드가 자기에게 붙은 구독자에게 보냄.
 *
 * @param user 개인 큐(/user/queue/...)로 보낼 때 받는 사람(MemberPrincipal.getName = publicId). 토픽이면 null
 * @param payloadJson 보낼 본문(JSON)
 */
public record RealtimeMessage(String destination, @Nullable String user, String payloadJson) {}
