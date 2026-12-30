package com.bantting.global.id;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UuidV7Test {

    @Test
    void 버전과_변형_비트가_맞다() {
        UUID uuid = UuidV7.generate(Clock.systemUTC());
        assertThat(uuid.version()).isEqualTo(7);
        assertThat(uuid.variant()).isEqualTo(2);
    }

    @Test
    void 앞_48비트는_밀리초_시각이다() {
        Instant now = Instant.parse("2026-12-04T00:00:00Z");
        UUID uuid = UuidV7.generate(Clock.fixed(now, ZoneOffset.UTC));
        assertThat(uuid.getMostSignificantBits() >>> 16).isEqualTo(now.toEpochMilli());
    }

    @Test
    void 시간이_늦으면_더_큰_값이다() {
        UUID earlier = UuidV7.generate(Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC));
        UUID later = UuidV7.generate(Clock.fixed(Instant.ofEpochMilli(2_000), ZoneOffset.UTC));
        assertThat(earlier.toString()).isLessThan(later.toString());
    }
}
