package com.bantting.member.repository;

import com.bantting.member.model.WithdrawnMemberRetention;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WithdrawnMemberRetentionRepository extends JpaRepository<WithdrawnMemberRetention, Long> {

    List<WithdrawnMemberRetention> findBySchoolIdAndSchoolAccountKey(Long schoolId, String schoolAccountKey);

    @Modifying
    @Query("delete from WithdrawnMemberRetention r where r.retainedUntil < :now")
    int deleteExpired(Instant now);
}
