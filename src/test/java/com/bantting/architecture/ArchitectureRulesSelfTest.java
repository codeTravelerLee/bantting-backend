package com.bantting.architecture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import archfixture.BadQueries;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

/** 규칙이 "아무것도 안 잡는 규칙"이 되지 않았는지: 일부러 어긴 코드에서 실제로 실패해야 함. */
class ArchitectureRulesSelfTest {

    final JavaClasses bad = new ClassFileImporter().importPackagesOf(BadQueries.class);

    @Test
    void JpaSort_unsafe를_잡는다() {
        assertThatThrownBy(() -> ArchitectureTest.동적_쿼리_조각_금지.check(bad))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("unsafe");
    }

    @Test
    void 리포지토리_밖의_createQuery를_잡는다() {
        assertThatThrownBy(() -> ArchitectureTest.쿼리_문자열은_리포지토리에서만.check(bad))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("createQuery");
    }

    @Test
    void 정렬을_받는_컨트롤러를_잡는다() {
        assertThatThrownBy(() -> ArchitectureTest.컨트롤러는_정렬을_받지_않는다.check(bad))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("Pageable");
    }
}
