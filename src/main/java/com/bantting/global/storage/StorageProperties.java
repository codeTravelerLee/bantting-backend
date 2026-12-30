package com.bantting.global.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 조직 S3 호환 스토리지 (IN-08). 로컬은 compose의 RustFS.
 *
 * @param endpoint 예: http://localhost:9000 (경로 방식 주소를 씀: endpoint/bucket/key)
 * @param publicEndpoint 브라우저가 접근하는 주소. 클러스터 안 주소와 다를 때만 지정 (비우면 endpoint)
 */
@ConfigurationProperties("bantting.storage")
public record StorageProperties(
        String endpoint, String publicEndpoint, String region, String bucket, String accessKey, String secretKey) {

    public String browserEndpoint() {
        return publicEndpoint == null || publicEndpoint.isBlank() ? endpoint : publicEndpoint;
    }
}
