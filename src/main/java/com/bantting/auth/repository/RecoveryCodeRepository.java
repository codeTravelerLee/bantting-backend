package com.bantting.auth.repository;

import com.bantting.auth.model.RecoveryCode;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RecoveryCodeRepository extends JpaRepository<RecoveryCode, Long> {

    /** 같은 코드를 두 탭에서 동시에 써도 한 번만 통과하도록 잠그고 읽음 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from RecoveryCode c where c.memberId = :memberId and c.codeHash = :codeHash and c.usedAt is null")
    Optional<RecoveryCode> findUnusedForUpdate(Long memberId, String codeHash);

    long countByMemberIdAndUsedAtIsNull(Long memberId);

    @Modifying
    @Query("delete from RecoveryCode c where c.memberId = :memberId")
    void deleteAllOf(Long memberId);
}
