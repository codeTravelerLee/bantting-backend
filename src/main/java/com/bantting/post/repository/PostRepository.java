package com.bantting.post.repository;

import com.bantting.post.model.Post;
import com.bantting.post.model.PostCategory;
import com.bantting.post.model.PostStatus;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PostRepository extends JpaRepository<Post, Long> {

    Optional<Post> findByPublicId(UUID publicId);

    /**
     * 참여·마감·입금처럼 집계와 정원이 걸린 변경은 글 행을 잠그고 함 (BE-22, SELECT ... FOR UPDATE).
     * 같은 글에 동시에 들어온 참여는 줄을 서서 처리되므로 정원을 넘지 않음.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Post p where p.publicId = :publicId")
    Optional<Post> findForUpdate(UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Post p where p.id = :id")
    Optional<Post> findByIdForUpdate(Long id);

    /** 마감 임박순 피드: (deadline, id) 커서. 제외 목록은 비면 안 되므로 호출부에서 -1을 넣음. */
    @Query("""
            select p from Post p
            where p.campusId = :campusId and p.status = com.bantting.post.model.PostStatus.OPEN
              and p.hiddenAt is null and p.deadlineAt > :now
              and (:category is null or p.category = :category)
              and p.authorId not in :excludedAuthors
              and (p.deadlineAt > :cursorDeadline or (p.deadlineAt = :cursorDeadline and p.id > :cursorId))
            order by p.deadlineAt asc, p.id asc
            """)
    List<Post> findFeedByDeadline(
            Long campusId, @Nullable PostCategory category, Collection<Long> excludedAuthors, Instant now,
            Instant cursorDeadline, Long cursorId, Limit limit);

    @Query("""
            select p from Post p
            where p.campusId = :campusId and p.status = com.bantting.post.model.PostStatus.OPEN
              and p.hiddenAt is null and p.deadlineAt > :now
              and (:category is null or p.category = :category)
              and p.authorId not in :excludedAuthors
              and p.id < :cursorId
            order by p.id desc
            """)
    List<Post> findFeedLatest(
            Long campusId, @Nullable PostCategory category, Collection<Long> excludedAuthors, Instant now,
            Long cursorId, Limit limit);

    /** 지도 화면 범위(bbox) 안의 모집 중 글 (ADR 0002). idx_post_map을 탐. */
    @Query("""
            select p from Post p
            where p.campusId = :campusId and p.status = com.bantting.post.model.PostStatus.OPEN
              and p.hiddenAt is null and p.deadlineAt > :now
              and p.place.lat between :south and :north and p.place.lng between :west and :east
              and p.authorId not in :excludedAuthors
            order by p.deadlineAt asc
            """)
    List<Post> findInBounds(
            Long campusId, BigDecimal south, BigDecimal north, BigDecimal west, BigDecimal east,
            Collection<Long> excludedAuthors, Instant now, Limit limit);

    /**
     * 전문 검색 (BE-27, ngram 파서). 다형 엔티티를 네이티브로 매핑하기 번거로워서 ID만 받고 엔티티는 따로 읽음.
     */
    @Query(
            value = """
                    select p.id from post p
                    where match(p.title, p.body) against (:query in boolean mode)
                      and p.school_id = :schoolId and p.status = 'OPEN' and p.hidden_at is null
                      and p.deleted_at is null and p.deadline_at > :now and p.id < :cursorId
                    order by p.id desc limit :limit
                    """,
            nativeQuery = true)
    List<Long> searchIds(String query, Long schoolId, Instant now, Long cursorId, int limit);

    List<Post> findByIdIn(Collection<Long> ids);

    @Query("select p from Post p where p.status = com.bantting.post.model.PostStatus.OPEN and p.deadlineAt <= :now")
    List<Post> findExpiredOpen(Instant now, Limit limit);

    @Query("""
            select p from Post p where p.status = com.bantting.post.model.PostStatus.CLOSED
              and p.paymentDueMinutes is not null and p.closedAt > :since
            """)
    List<Post> findCollectingSince(Instant since);

    @Query("""
            select count(p) > 0 from Post p where p.authorId = :memberId
              and p.status = com.bantting.post.model.PostStatus.CLOSED and p.paymentDueMinutes is not null
            """)
    boolean isCollectingPayment(Long memberId);

    List<Post> findByAuthorIdAndStatusIn(Long authorId, Collection<PostStatus> statuses);
}
