package com.bantting.moderation.repository;

import com.bantting.moderation.model.Sanction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SanctionRepository extends JpaRepository<Sanction, Long> {

    List<Sanction> findByMemberIdOrderByIdDesc(Long memberId);

    long countByMemberIdAndRevokedAtIsNull(Long memberId);
}
