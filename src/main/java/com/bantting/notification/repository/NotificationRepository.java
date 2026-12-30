package com.bantting.notification.repository;

import com.bantting.notification.model.Notification;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("select n from Notification n where n.memberId = :memberId and n.id < :before order by n.id desc")
    List<Notification> findPage(Long memberId, Long before, Limit limit);

    long countByMemberIdAndReadAtIsNull(Long memberId);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.memberId = :memberId and n.readAt is null")
    int markAllRead(Long memberId, Instant now);

    @Modifying
    @Query(value = "delete from notification where created_at < :before limit 5000", nativeQuery = true)
    int deleteOlderThan(Instant before);
}
