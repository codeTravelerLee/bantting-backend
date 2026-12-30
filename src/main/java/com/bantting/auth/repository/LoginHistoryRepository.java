package com.bantting.auth.repository;

import com.bantting.auth.model.LoginHistory;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {

    @Modifying
    @Query(value = "delete from login_history where created_at < :before limit 5000", nativeQuery = true)
    int deleteOlderThan(Instant before);
}
