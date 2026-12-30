package com.bantting.chat.controller;

import com.bantting.chat.service.ChatService;
import com.bantting.global.security.MemberPrincipal;
import java.util.UUID;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket + STOMP (NT-01). 인증은 핸드셰이크(HTTP)의 세션 쿠키로 끝남 — /ws도 로그인이 필요함.
 * CSWSH(사이트 간 웹소켓 탈취)는 Origin 검사로 막음: 허용 오리진을 지정하지 않으면 Spring은 같은 오리진만 받음.
 * 하트비트 25초: ingress 유휴 타임아웃(1시간)보다 훨씬 짧게 해서 끊김을 빨리 알아챔 (IN-16).
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final ChatService chatService;

    public WebSocketConfig(ChatService chatService) {
        this.chatService = chatService;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        ThreadPoolTaskScheduler heartbeat = new ThreadPoolTaskScheduler();
        heartbeat.setPoolSize(1);
        heartbeat.setThreadNamePrefix("ws-heartbeat-");
        heartbeat.initialize();
        registry.enableSimpleBroker("/topic", "/queue").setHeartbeatValue(new long[] {25_000, 25_000}).setTaskScheduler(heartbeat);
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    /** 구독 권한: /topic/posts/{id}는 그 반띵 참여자만. 남의 채팅방을 엿들을 수 없게. */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }
                if (accessor.getCommand() == StompCommand.CONNECT
                        && !(accessor.getUser() instanceof Authentication auth && auth.getPrincipal() instanceof MemberPrincipal)) {
                    throw new AccessDeniedException("login required");
                }
                if (accessor.getCommand() == StompCommand.SUBSCRIBE) {
                    String destination = accessor.getDestination();
                    if (destination == null) {
                        throw new AccessDeniedException("no destination");
                    }
                    if (destination.startsWith("/topic/posts/")) {
                        UUID postId = UUID.fromString(destination.substring("/topic/posts/".length()));
                        Long memberId = ((MemberPrincipal) ((Authentication) accessor.getUser()).getPrincipal()).memberId();
                        if (!chatService.canSubscribe(memberId, postId)) {
                            throw new AccessDeniedException("not a participant");
                        }
                    } else if (!destination.startsWith("/user/queue/")) {
                        throw new AccessDeniedException("unknown destination");
                    }
                }
                return message;
            }
        });
    }
}
