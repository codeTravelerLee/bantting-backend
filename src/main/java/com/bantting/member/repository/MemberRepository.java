package com.bantting.member.repository;

import com.bantting.member.model.Member;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsBySchoolIdAndSchoolAccountKey(Long schoolId, String schoolAccountKey);

    boolean existsBySchoolIdAndNickname(Long schoolId, String nickname);

    Optional<Member> findByPublicId(UUID publicId);

    List<Member> findByIdIn(Collection<Long> ids);

    @Query("select m.schoolEmail from Member m where m.schoolId = :schoolId and m.schoolAccountKey = :key")
    Optional<String> findSchoolEmailByAccountKey(Long schoolId, String key);

    @Query("select m from Member m where m.schoolId = :schoolId and m.schoolAccountKey = :key")
    Optional<Member> findByAccountKey(Long schoolId, String key);

    /**
     * 실패 횟수 +1, 임계값에 닿으면 잠그고 횟수를 0으로. 읽고-고치고-쓰기 대신 UPDATE 한 문장이라
     * 동시에 여러 번 틀려도 횟수가 빠지지 않음 (lost update 없음).
     *
     * <p>주의: MySQL은 SET을 왼쪽부터 평가하고, 뒤 식은 앞에서 바뀐 값을 봄. 그래서 locked_until을
     * failed_login_count보다 먼저 씀 — 두 식 모두 "바뀌기 전" 횟수를 보게.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Member m set
                m.lockedUntil = case when m.failedLoginCount + 1 >= :threshold then :lockUntil else m.lockedUntil end,
                m.failedLoginCount = case when m.failedLoginCount + 1 >= :threshold then 0 else m.failedLoginCount + 1 end,
                m.updatedAt = :now
            where m.id = :id
            """)
    int recordLoginFailure(Long id, int threshold, Instant lockUntil, Instant now);

    /** 소셜 로그인은 비밀번호 실패 횟수를 건드리지 않음 (소셜로 들어와서 비밀번호 잠금을 풀 수 있으면 안 됨). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Member m set m.lastLoginAt = :now, m.updatedAt = :now where m.id = :id")
    int recordSocialLogin(Long id, Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Member m set
                m.failedLoginCount = 0,
                m.lockedUntil = null,
                m.lastLoginAt = :now,
                m.passwordHash = coalesce(:upgradedHash, m.passwordHash),
                m.updatedAt = :now
            where m.id = :id
            """)
    int recordLoginSuccess(Long id, @Nullable String upgradedHash, Instant now);
}
