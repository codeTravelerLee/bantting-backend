package com.bantting.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import com.bantting.moderation.model.SanctionType;
import org.junit.jupiter.api.Test;

class SanctionTypeTest {

    @Test
    void 경고_7일_30일_영구_순서로_올라간다() {
        assertThat(SanctionType.next(0)).isEqualTo(SanctionType.WARNING);
        assertThat(SanctionType.next(1)).isEqualTo(SanctionType.SUSPENSION_7D);
        assertThat(SanctionType.next(2)).isEqualTo(SanctionType.SUSPENSION_30D);
        assertThat(SanctionType.next(3)).isEqualTo(SanctionType.BAN);
        assertThat(SanctionType.next(10)).isEqualTo(SanctionType.BAN);
    }
}
