package com.bantting.post.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FulltextTermsTest {

    @Test
    void 불리언_모드_연산자를_지운다() {
        assertThat(PostQueryService.toFulltextTerms("+치킨 -피자 \"율전\" 마라*  (탕) ~a <b> @3"))
                .isEqualTo("치킨 피자 율전 마라 탕 a b 3");
    }

    @Test
    void 연산자만_있으면_빈_문자열_검색_안_함() {
        assertThat(PostQueryService.toFulltextTerms("++ -- **")).isEmpty();
    }
}
