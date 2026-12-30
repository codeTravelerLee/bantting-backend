package com.bantting.member.repository;

import com.bantting.member.model.MemberStats;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** 집계는 모두 UPDATE 한 문장으로 올림 (동시에 끝나는 반띵·후기에도 숫자가 빠지지 않게). */
public interface MemberStatsRepository extends JpaRepository<MemberStats, Long> {

    List<MemberStats> findByMemberIdIn(Collection<Long> memberIds);

    @Modifying
    @Query("update MemberStats s set s.completedCount = s.completedCount + 1, s.updatedAt = :now where s.memberId in :ids")
    int incrementCompleted(Collection<Long> ids, Instant now);

    @Modifying
    @Query("update MemberStats s set s.hostedCount = s.hostedCount + 1, s.updatedAt = :now where s.memberId = :id")
    int incrementHosted(Long id, Instant now);

    @Modifying
    @Query("""
            update MemberStats s set s.reviewCount = s.reviewCount + 1, s.ratingSum = s.ratingSum + :rating,
                s.updatedAt = :now where s.memberId = :id
            """)
    int addReview(Long id, int rating, Instant now);
}
