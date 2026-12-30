package com.bantting.moderation.repository;

import com.bantting.moderation.model.Report;
import com.bantting.moderation.model.ReportStatus;
import com.bantting.moderation.model.ReportTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndTargetTypeAndTargetId(Long reporterId, ReportTargetType type, Long targetId);

    long countByTargetTypeAndTargetIdAndStatus(ReportTargetType type, Long targetId, ReportStatus status);

    Page<Report> findByStatusOrderByIdDesc(ReportStatus status, Pageable pageable);
}
