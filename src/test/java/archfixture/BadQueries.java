package archfixture;

import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.JpaSort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** ArchitectureRulesSelfTest 전용. 앱 패키지(com.bantting) 밖에 둬서 스프링 컴포넌트 스캔에 안 잡힘: 규칙을 일부러 어기는 코드. 실행되지 않음. */
public final class BadQueries {

    private BadQueries() {}

    static Object sortByUserInput(String column) {
        return JpaSort.unsafe(column);
    }

    static Object concatQuery(EntityManager em, String name) {
        return em.createQuery("select m from Member m where m.nickname = '" + name + "'");
    }

    @RestController
    static class SortingController {
        @GetMapping("/bad")
        String list(Pageable pageable) {
            return pageable.toString();
        }
    }
}
