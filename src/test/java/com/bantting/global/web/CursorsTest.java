package com.bantting.global.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bantting.global.error.BusinessException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class CursorsTest {

    @Test
    void 왕복() {
        assertThat(Cursors.decodeLongs(Cursors.encode(1700000000000L, 42L), 2)).containsExactly(1700000000000L, 42L);
        assertThat(Cursors.decodeLongs(null, 1, Long.MAX_VALUE)).containsExactly(Long.MAX_VALUE);
    }

    @Test
    void 숫자가_아니거나_형식이_틀리면_400용_예외() {
        for (String raw : new String[] {"1 OR 1=1", "1:2", "", "99999999999999999999"}) {
            String cursor = Base64.getUrlEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
            assertThatThrownBy(() -> Cursors.decodeLongs(cursor, 1)).isInstanceOf(BusinessException.class);
        }
        assertThatThrownBy(() -> Cursors.decodeLongs("%%%not-base64", 1)).isInstanceOf(BusinessException.class);
    }
}
