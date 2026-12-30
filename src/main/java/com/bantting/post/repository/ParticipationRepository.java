package com.bantting.post.repository;

import com.bantting.post.model.Participation;
import com.bantting.post.model.ParticipationStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ParticipationRepository extends JpaRepository<Participation, Long> {

    Optional<Participation> findByPostIdAndMemberId(Long postId, Long memberId);

    List<Participation> findByPostIdAndStatusOrderByJoinedAt(Long postId, ParticipationStatus status);

    List<Participation> findByPostIdInAndMemberId(Collection<Long> postIds, Long memberId);

    List<Participation> findByReconfirmDueAtBefore(Instant now, Limit limit);

    @Query("""
            select count(pa) > 0 from Participation pa, Post p
            where pa.postId = p.id and pa.memberId = :memberId
              and pa.status = com.bantting.post.model.ParticipationStatus.JOINED
              and p.status in (com.bantting.post.model.PostStatus.OPEN, com.bantting.post.model.PostStatus.CLOSED)
            """)
    boolean hasActive(Long memberId);

    /** 내가 방장이거나 참여한 글 (최신순 커서) */
    @Query("""
            select pa.postId from Participation pa
            where pa.memberId = :memberId and pa.status = com.bantting.post.model.ParticipationStatus.JOINED
              and pa.role = :role and pa.postId < :cursorId
            order by pa.postId desc
            """)
    List<Long> findMyPostIds(Long memberId, com.bantting.post.model.ParticipationRole role, Long cursorId, Limit limit);

    /**
     * 채팅 탭: 내가 참여 중인 글. 진행 중(모집·입금)이거나, 끝난 지 얼마 안 된 글(후기·마무리 대화용).
     * 취소된 글과 내가 나간 글은 뺌.
     */
    @Query("""
            select p.id from Participation pa, Post p
            where pa.postId = p.id and pa.memberId = :memberId
              and pa.status = com.bantting.post.model.ParticipationStatus.JOINED
              and (p.status in (com.bantting.post.model.PostStatus.OPEN, com.bantting.post.model.PostStatus.CLOSED)
                   or (p.status = com.bantting.post.model.PostStatus.DONE and p.doneAt > :doneSince))
            order by p.id desc
            """)
    List<Long> findChatPostIds(Long memberId, java.time.Instant doneSince, Limit limit);
}
