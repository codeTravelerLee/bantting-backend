package com.bantting.global.storage;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 오브젝트 스토리지 창구. 버킷은 비공개 — 브라우저는 서명 URL로만 올리고 읽음.
 * 서버가 직접 하는 HEAD·DELETE도 같은 서명 URL로 보냄 (요청 서명 코드를 따로 두지 않으려고).
 */
@Component
@EnableConfigurationProperties(StorageProperties.class)
public class ObjectStorage {

    private static final Logger log = LoggerFactory.getLogger(ObjectStorage.class);

    /** 읽기 URL 유효 시간. 서명 시각을 정시로 내려서 한 시간 동안 같은 URL → 브라우저 캐시가 먹음. */
    static final Duration READ_TTL = Duration.ofHours(2);

    private final StorageProperties props;
    private final SigV4Presigner presigner;
    private final RestClient http = RestClient.create();
    private final Clock clock;

    public ObjectStorage(StorageProperties props, Clock clock) {
        this.props = props;
        this.presigner = new SigV4Presigner(props.accessKey(), props.secretKey(), props.region());
        this.clock = clock;
    }

    public URI uploadUrl(String key, String contentType, Duration ttl) {
        return presigner.presign("PUT", URI.create(props.browserEndpoint()), props.bucket(), key, clock.instant(), ttl, contentType);
    }

    public URI readUrl(String key) {
        Instant hour = clock.instant().truncatedTo(ChronoUnit.HOURS);
        return presigner.presign("GET", URI.create(props.browserEndpoint()), props.bucket(), key, hour, READ_TTL, null);
    }

    /** 객체 크기·타입. 없으면 empty */
    public Optional<ObjectInfo> head(String key) {
        URI url = presigner.presign("HEAD", URI.create(props.endpoint()), props.bucket(), key, clock.instant(), Duration.ofMinutes(1), null);
        try {
            var response = http.head().uri(url).retrieve().toBodilessEntity();
            return Optional.of(new ObjectInfo(
                    response.getHeaders().getContentLength(),
                    String.valueOf(response.getHeaders().getContentType())));
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    public void delete(String key) {
        URI url = presigner.presign("DELETE", URI.create(props.endpoint()), props.bucket(), key, clock.instant(), Duration.ofMinutes(1), null);
        HttpStatusCode status = http.delete().uri(url).retrieve().toBodilessEntity().getStatusCode();
        if (!status.is2xxSuccessful()) {
            log.warn("Object delete failed: status={}", status);
        }
    }

    public record ObjectInfo(long size, String contentType) {}
}
