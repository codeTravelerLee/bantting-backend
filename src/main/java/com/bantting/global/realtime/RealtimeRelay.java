package com.bantting.global.realtime;

import com.bantting.global.json.JsonCodec;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.util.MimeTypeUtils;
import org.springframework.messaging.MessageHeaders;
import java.util.Map;

/** Redis 채널을 듣고 이 파드에 붙은 웹소켓 구독자에게 전달함. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication
public class RealtimeRelay {

    private static final Logger log = LoggerFactory.getLogger(RealtimeRelay.class);

    @Bean
    RedisMessageListenerContainer realtimeListenerContainer(
            RedisConnectionFactory connectionFactory,
            RealtimePublisher publisher,
            SimpMessagingTemplate messaging,
            JsonCodec json) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        MessageListener listener = (message, pattern) -> {
            try {
                RealtimeMessage m = json.read(new String(message.getBody(), StandardCharsets.UTF_8), RealtimeMessage.class);
                // 본문은 이미 JSON 문자열이라 다시 직렬화하지 않고 그대로 보냄
                byte[] body = m.payloadJson().getBytes(StandardCharsets.UTF_8);
                Map<String, Object> headers = Map.of(MessageHeaders.CONTENT_TYPE, MimeTypeUtils.APPLICATION_JSON);
                if (m.user() != null) {
                    messaging.convertAndSendToUser(m.user(), m.destination(), body, headers);
                } else {
                    messaging.convertAndSend(m.destination(), body, headers);
                }
            } catch (RuntimeException e) {
                log.warn("Realtime relay failed", e);
            }
        };
        container.addMessageListener(listener, new ChannelTopic(publisher.channel()));
        return container;
    }
}
