package com.bantting.global.json;

import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * JSON 칼럼(MySQL json)은 엔티티에서 String으로 들고 여기서 변환함.
 * Hibernate의 JSON 매핑은 Jackson 2를 찾는데 Boot 4는 Jackson 3라서, 의존성을 늘리는 대신 직접 다룸.
 * 엔티티 쪽은 {@code @Column(columnDefinition = "json")} — 스키마 검증이 칼럼 정의로 타입을 맞춤.
 */
@Component
public class JsonCodec {

    private final JsonMapper mapper;

    public JsonCodec(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object value) {
        return mapper.writeValueAsString(value);
    }

    public <T> T read(String json, TypeReference<T> type) {
        return mapper.readValue(json, type);
    }

    public <T> T read(String json, Class<T> type) {
        return mapper.readValue(json, type);
    }
}
