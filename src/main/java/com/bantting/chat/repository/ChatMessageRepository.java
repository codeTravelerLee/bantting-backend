package com.bantting.chat.repository;

import com.bantting.chat.model.ChatMessage;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /** 위로 스크롤하며 과거 메시지 (id 내림차순 커서) */
    @Query("select m from ChatMessage m where m.postId = :postId and m.deletedAt is null and m.id < :before order by m.id desc")
    List<ChatMessage> findPage(Long postId, Long before, Limit limit);

    Optional<ChatMessage> findByPostIdAndSenderIdAndClientMessageId(Long postId, Long senderId, String clientMessageId);

    long countByPostIdAndIdGreaterThanAndDeletedAtIsNull(Long postId, Long id);

    /** 방마다 마지막 메시지 한 개 (채팅 탭). 방 수와 상관없이 쿼리 한 번 */
    @Query("""
            select m from ChatMessage m where m.id in (
                select max(m2.id) from ChatMessage m2
                where m2.postId in :postIds and m2.deletedAt is null group by m2.postId)
            """)
    List<ChatMessage> findLatestIn(Collection<Long> postIds);

    /** 방마다 안 읽은 수: 내 읽음 위치보다 뒤의 메시지. 읽은 적 없으면 전부. [postId, count] */
    @Query("""
            select m.postId, count(m) from ChatMessage m
            left join ChatReadCursor c on c.id.postId = m.postId and c.id.memberId = :memberId
            where m.postId in :postIds and m.deletedAt is null and m.id > coalesce(c.lastReadMessageId, 0)
              and (m.senderId is null or m.senderId <> :memberId)
            group by m.postId
            """)
    List<Object[]> countUnreadIn(Collection<Long> postIds, Long memberId);

    @Modifying
    @Query(value = "delete from chat_message where created_at < :before limit 5000", nativeQuery = true)
    int deleteOlderThan(Instant before);
}
