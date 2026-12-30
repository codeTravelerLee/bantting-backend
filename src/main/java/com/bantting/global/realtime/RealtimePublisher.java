package com.bantting.global.realtime;

import com.bantting.global.json.JsonCodec;
import com.bantting.global.redis.RedisKeys;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RealtimePublisher {

    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final JsonCodec json;

    public RealtimePublisher(StringRedisTemplate redis, RedisKeys keys, JsonCodec json) {
        this.redis = redis;
        this.keys = keys;
        this.json = json;
    }

    public void toTopic(String destination, Object payload) {
        publish(new RealtimeMessage(destination, null, json.write(payload)));
    }

    public void toUser(String userName, String destination, Object payload) {
        publish(new RealtimeMessage(destination, userName, json.write(payload)));
    }

    private void publish(RealtimeMessage message) {
        redis.convertAndSend(channel(), json.write(message));
    }

    String channel() {
        return keys.of("realtime");
    }
}
