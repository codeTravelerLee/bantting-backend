package com.bantting.global.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SigV4PresignerTest {

    /** AWS 문서의 공식 예제 (sigv4-query-string-auth.html, "Example"): 값이 하나라도 틀리면 서명이 달라짐 */
    @Test
    void matchesAwsDocumentationExample() {
        SigV4Presigner presigner = new SigV4Presigner(
                "AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY", "us-east-1");

        URI url = presigner.presign("GET", URI.create("https://examplebucket.s3.amazonaws.com"), "test.txt",
                Instant.parse("2013-05-24T00:00:00Z"), Duration.ofHours(24), null);

        assertThat(url.toString()).endsWith(
                "X-Amz-Signature=aeeed9bbccd4d02ee5c0109b86d86835f995330da4c265957d157751f604d404");
        assertThat(url.toString()).startsWith("https://examplebucket.s3.amazonaws.com/test.txt?X-Amz-Algorithm=AWS4-HMAC-SHA256");
    }

    @Test
    void pathStyleKeepsSlashesInKeyAndPort() {
        SigV4Presigner presigner = new SigV4Presigner("k", "s", "us-east-1");

        URI url = presigner.presign("PUT", URI.create("http://localhost:9000"), "bucket", "posts/2026/12/a b.jpg",
                Instant.parse("2026-12-05T00:00:00Z"), Duration.ofMinutes(5), "image/jpeg");

        assertThat(url.toString())
                .startsWith("http://localhost:9000/bucket/posts/2026/12/a%20b.jpg?")
                .contains("X-Amz-SignedHeaders=content-type%3Bhost")
                .contains("X-Amz-Expires=300");
    }
}
