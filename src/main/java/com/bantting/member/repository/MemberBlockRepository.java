package com.bantting.member.repository;

import com.bantting.member.model.MemberBlock;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MemberBlockRepository extends JpaRepository<MemberBlock, MemberBlock.Key> {

    List<MemberBlock> findByIdBlockerIdOrderByCreatedAtDesc(Long blockerId);

    /** 내가 차단했거나 나를 차단한 사람 (양방향) */
    @Query("""
            select case when b.id.blockerId = :memberId then b.id.blockedId else b.id.blockerId end
            from MemberBlock b where b.id.blockerId = :memberId or b.id.blockedId = :memberId
            """)
    List<Long> findRelatedIds(Long memberId);

    @Query("""
            select count(b) > 0 from MemberBlock b
            where (b.id.blockerId = :a and b.id.blockedId = :b) or (b.id.blockerId = :b and b.id.blockedId = :a)
            """)
    boolean existsEither(Long a, Long b);
}
