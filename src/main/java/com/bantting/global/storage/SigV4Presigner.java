package com.bantting.global.storage;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.jspecify.annotations.Nullable;

/**
 * AWS Signature V4 쿼리 서명 (S3 presigned URL). S3 호환 스토리지(RustFS, Ceph, AWS S3 등) 공통 규격.
 * SDK 대신 직접 구현한 이유: 우리가 쓰는 건 "URL 서명" 하나뿐이고, 표준이 고정돼 있어 코드가 짧음.
 * 참고: https://docs.aws.amazon.com/AmazonS3/latest/API/sigv4-query-string-auth.html
 */
final class SigV4Presigner {

    private static final DateTimeFormatter AMZ_DATE = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final String accessKey;
    private final String secretKey;
    private final String region;

    SigV4Presigner(String accessKey, String secretKey, String region) {
        this.accessKey = accessKey;
        this.secretKey = secretKey;
        this.region = region;
    }

    /**
     * @param contentType PUT일 때 서명에 넣으면 클라이언트가 정확히 이 Content-Type으로만 올릴 수 있음
     */
    URI presign(String method, URI endpoint, String bucket, String key, Instant signedAt, Duration ttl, @Nullable String contentType) {
        return presign(method, URI.create(endpoint.toString().replaceAll("/$", "") + "/" + encode(bucket, false)),
                key, signedAt, ttl, contentType);
    }

    /** @param base 버킷까지 포함한 주소. 경로 방식(endpoint/bucket)이든 가상 호스트 방식(bucket.host)이든 */
    URI presign(String method, URI base, String key, Instant signedAt, Duration ttl, @Nullable String contentType) {
        String amzDate = AMZ_DATE.format(signedAt);
        String date = DATE.format(signedAt);
        String scope = date + "/" + region + "/s3/aws4_request";
        String host = base.getPort() == -1 ? base.getHost() : base.getHost() + ":" + base.getPort();
        String path = (base.getRawPath() == null ? "" : base.getRawPath().replaceAll("/$", "")) + "/" + encode(key, true);

        String signedHeaders = contentType == null ? "host" : "content-type;host";
        String canonicalHeaders = (contentType == null ? "" : "content-type:" + contentType + "\n") + "host:" + host + "\n";

        Map<String, String> query = new TreeMap<>();
        query.put("X-Amz-Algorithm", "AWS4-HMAC-SHA256");
        query.put("X-Amz-Credential", accessKey + "/" + scope);
        query.put("X-Amz-Date", amzDate);
        query.put("X-Amz-Expires", Long.toString(ttl.toSeconds()));
        query.put("X-Amz-SignedHeaders", signedHeaders);
        String canonicalQuery = query.entrySet().stream()
                .map(e -> encode(e.getKey(), false) + "=" + encode(e.getValue(), false))
                .collect(Collectors.joining("&"));

        String canonicalRequest = String.join("\n", method, path, canonicalQuery, canonicalHeaders, signedHeaders, "UNSIGNED-PAYLOAD");
        String stringToSign = String.join("\n", "AWS4-HMAC-SHA256", amzDate, scope, hex(sha256(canonicalRequest)));

        byte[] signingKey = hmac(hmac(hmac(hmac(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), date), region), "s3"), "aws4_request");
        String signature = hex(hmac(signingKey, stringToSign));

        return URI.create(base.getScheme() + "://" + host + path + "?" + canonicalQuery + "&X-Amz-Signature=" + signature);
    }

    /** RFC 3986 unreserved(A-Z a-z 0-9 - _ . ~)만 그대로, 나머지는 %XX. 경로의 '/'는 키 안에서 유지함. */
    static String encode(String value, boolean keepSlash) {
        StringBuilder sb = new StringBuilder();
        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (b & 0xff);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '~' || (keepSlash && c == '/')) {
                sb.append(c);
            } else {
                sb.append('%').append(String.format("%02X", b & 0xff));
            }
        }
        return sb.toString();
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }
}
