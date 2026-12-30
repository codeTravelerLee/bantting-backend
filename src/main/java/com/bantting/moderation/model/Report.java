package com.bantting.moderation.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 신고. 신고 시점의 내용을 snapshot으로 남김 (대상이 수정·삭제돼도 판단 근거 유지). */
@Getter
@Entity
@Table(name = "report")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private ReportTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReportReason reason;

    @Column(length = 1000)
    private @Nullable String detail;

    @Column(nullable = false, columnDefinition = "json")
    private String snapshot;

    @Column(name = "evidence_object_key", length = 300)
    private @Nullable String evidenceObjectKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status;

    @Column(name = "handled_by")
    private @Nullable Long handledBy;

    @Column(name = "handled_at")
    private @Nullable Instant handledAt;

    @Column(name = "resolution_note", length = 1000)
    private @Nullable String resolutionNote;

    public static Report open(Long reporterId, ReportTargetType type, Long targetId, ReportReason reason, @Nullable String detail, String snapshotJson) {
        Report r = new Report();
        r.reporterId = reporterId;
        r.targetType = type;
        r.targetId = targetId;
        r.reason = reason;
        r.detail = detail;
        r.snapshot = snapshotJson;
        r.status = ReportStatus.OPEN;
        return r;
    }

    public void handle(ReportStatus status, Long adminId, @Nullable String note, Instant now) {
        this.status = status;
        this.handledBy = adminId;
        this.resolutionNote = note;
        this.handledAt = now;
    }
}
