package com.bantting.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** CLAUDE.md의 계층 규칙을 강제함. 규칙을 바꾸려면 이 테스트와 CLAUDE.md를 함께 바꿈. */
@AnalyzeClasses(packages = "com.bantting", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule 계층은_위에서_아래로만_의존한다 = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Controller").definedBy("..controller..")
            .layer("Service").definedBy("..service..")
            .layer("Repository").definedBy("..repository..")
            .layer("Model").definedBy("..model..")
            .whereLayer("Controller").mayNotBeAccessedByAnyLayer()
            .whereLayer("Service").mayOnlyBeAccessedByLayers("Controller", "Service")
            .whereLayer("Repository").mayOnlyBeAccessedByLayers("Service")
            // 컨트롤러가 enum(PostCategory 등)을 파라미터로 받는 건 허용. 엔티티 의존은 아래 규칙이 막음.
            .whereLayer("Model").mayOnlyBeAccessedByLayers("Controller", "Service", "Repository", "Model");

    @ArchTest
    static final ArchRule 컨트롤러는_엔티티를_모른다 = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().areAnnotatedWith(jakarta.persistence.Entity.class)
            .orShould().dependOnClassesThat().areAnnotatedWith(jakarta.persistence.Embeddable.class);

    @ArchTest
    static final ArchRule DTO는_record다 = classes()
            .that().resideInAPackage("..dto..")
            .and().areTopLevelClasses()
            .should().beRecords();

    @ArchTest
    static final ArchRule 기능끼리_순환하지_않는다 = slices()
            .matching("com.bantting.(*)..")
            .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule 시각은_Clock으로_얻는다 = noClasses()
            .that().resideOutsideOfPackage("..global.config..")
            .should().callMethod(java.time.Instant.class, "now")
            .orShould().callMethod(java.time.LocalDateTime.class, "now");

    /**
     * SQL 인젝션 방지: 쿼리 문자열을 런타임에 만드는 API는 리포지토리 밖에서 금지.
     * 리포지토리는 @Query 상수 + 바인딩 파라미터만 씀 (리뷰에서 확인). ShedLock 설정만 예외.
     */
    @ArchTest
    static final ArchRule 쿼리_문자열은_리포지토리에서만 = noClasses()
            .that().resideOutsideOfPackages("..repository..", "..global.config..")
            .should().callMethod(jakarta.persistence.EntityManager.class, "createQuery", String.class)
            .orShould().callMethod(jakarta.persistence.EntityManager.class, "createNativeQuery", String.class)
            .orShould().dependOnClassesThat().haveFullyQualifiedName("org.springframework.jdbc.core.JdbcTemplate")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("org.springframework.jdbc.core.simple.JdbcClient");

    /**
     * 동적 쿼리 빌더의 "문자열이 쿼리에 그대로 들어가는" API 금지. 지금은 QueryDSL이 없지만 누가 다시 넣어도 막힘.
     * - QueryDSL Expressions.stringTemplate/booleanTemplate/... : 템플릿 문자열이 JPQL에 그대로 붙음
     * - PathBuilder.get(String) : 경로(컬럼) 이름이 JPQL에 그대로 붙음 → 정렬·필터 컬럼을 입력으로 받으면 주입
     * - JpaSort.unsafe : 정렬식을 검증 없이 JPQL에 붙임
     */
    @ArchTest
    static final ArchRule 동적_쿼리_조각_금지 = noClasses()
            .should().callMethodWhere(DescribedPredicate.describe(
                    "QueryDSL template/PathBuilder or JpaSort.unsafe",
                    (JavaMethodCall call) -> {
                        String owner = call.getTargetOwner().getName();
                        String name = call.getName();
                        return (owner.startsWith("com.querydsl.") && name.toLowerCase(java.util.Locale.ROOT).contains("template"))
                                || owner.equals("com.querydsl.core.types.dsl.PathBuilder")
                                || (owner.equals("org.springframework.data.jpa.domain.JpaSort") && name.equals("unsafe"));
                    }))
            .orShould().callConstructorWhere(DescribedPredicate.describe(
                    "new PathBuilder",
                    (JavaConstructorCall call) -> call.getTargetOwner().getName().equals("com.querydsl.core.types.dsl.PathBuilder")));

    /** ?sort=password_hash 같은 걸 받는 길을 원천 차단. 페이지는 서버가 PageRequest.of(page, 고정크기)로 만듦. */
    @ArchTest
    static final ArchRule 컨트롤러는_정렬을_받지_않는다 = noClasses()
            .that().areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
            .should().dependOnClassesThat().haveFullyQualifiedName("org.springframework.data.domain.Pageable")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("org.springframework.data.domain.Sort")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("org.springframework.data.domain.PageRequest");
}
