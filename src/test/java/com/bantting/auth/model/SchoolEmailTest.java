package com.bantting.auth.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SchoolEmailTest {

    @ParameterizedTest
    @ValueSource(strings = {"hong@skku.edu", "hong@g.skku.edu", " Hong@SKKU.edu ", "hong+bantting@g.skku.edu"})
    void 같은_그룹이면_아이디가_같을_때_같은_계정이다(String raw) {
        assertThat(SchoolEmail.of(raw).accountKey("skku")).isEqualTo("skku:hong");
    }

    @Test
    void 아이디가_다르면_다른_계정이다() {
        assertThat(SchoolEmail.of("hong2@skku.edu").accountKey("skku")).isNotEqualTo("skku:hong");
    }

    @Test
    void 그룹이_없으면_도메인까지_포함한다() {
        assertThat(SchoolEmail.of("hong+x@staff.skku.edu").accountKey(null)).isEqualTo("hong@staff.skku.edu");
    }

    @Test
    void 가린_주소() {
        assertThat(SchoolEmail.of("hong@g.skku.edu").masked()).isEqualTo("h***@g.skku.edu");
    }
}
