package com.bantting.moderation.service;

import com.bantting.chat.service.ChatService;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.json.JsonCodec;
import com.bantting.global.web.OffsetPage;
import com.bantting.member.dto.MemberSummary;
import com.bantting.member.service.MemberCommandService;
import com.bantting.member.service.MemberQueryService;
import com.bantting.moderation.dto.AdminReportResponse;
import com.bantting.moderation.dto.ResolveReportRequest;
import com.bantting.moderation.dto.SanctionResponse;
import com.bantting.moderation.model.Report;
import com.bantting.moderation.model.ReportStatus;
import com.bantting.moderation.model.Sanction;
import com.bantting.moderation.model.SanctionType;
import com.bantting.moderation.repository.ReportRepository;
import com.bantting.moderation.repository.SanctionRepository;
import com.bantting.notification.dto.Notice;
import com.bantting.notification.model.NotificationType;
import com.bantting.notification.service.NotificationService;
import com.bantting.post.service.PostCommandService;
import com.bantting.review.service.ReviewService;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

/** 관리자 처리: 신고 판정, 숨김, 단계적 제재, 해제 */
@Service
@RequiredArgsConstructor
public class ModerationService {

    private final ReportRepository reportRepository;
    private final SanctionRepository sanctionRepository;
    private final MemberQueryService memberQueryService;
    private final MemberCommandService memberCommandService;
    private final PostCommandService postCommandService;
    private final ChatService chatService;
    private final ReviewService reviewService;
    private final NotificationService notificationService;
    private final JsonCodec json;
    private final Clock clock;

    @Transactional(readOnly = true)
    public OffsetPage<AdminReportResponse> reports(ReportStatus status, int page, int size) {
        Page<Report> reports = reportRepository.findByStatusOrderByIdDesc(status, PageRequest.of(page, size));
        Set<Long> ids = new HashSet<>();
        reports.forEach(r -> ids.add(r.getReporterId()));
        Map<Long, MemberSummary> members = memberQueryService.getSummaries(ids);
        return OffsetPage.of(reports.map(r -> new AdminReportResponse(
                r.getId(), members.get(r.getReporterId()), r.getTargetType(), r.getTargetId(),
                r.getTargetType() == com.bantting.moderation.model.ReportTargetType.MEMBER
                        ? memberQueryService.getSummaries(List.of(r.getTargetId())).get(r.getTargetId()) : null,
                r.getReason(), r.getDetail(), json.read(r.getSnapshot(), new TypeReference<Map<String, Object>>() {}),
                r.getStatus(), reportRepository.countByTargetTypeAndTargetIdAndStatus(r.getTargetType(), r.getTargetId(), ReportStatus.OPEN),
                r.getCreatedAt())));
    }

    @Transactional
    public void resolve(Long adminId, Long reportId, ResolveReportRequest request) {
        Report report = reportRepository.findById(reportId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (report.getStatus() != ReportStatus.OPEN) {
            throw new BusinessException(ErrorCode.CONFLICT);
        }
        Instant now = clock.instant();
        boolean accept = request.accept();
        report.handle(accept ? ReportStatus.RESOLVED : ReportStatus.REJECTED, adminId, request.note(), now);
        if (accept && request.hideTarget()) {
            switch (report.getTargetType()) {
                case POST -> postCommandService.setHidden(report.getTargetId(), true);
                case CHAT_MESSAGE -> chatService.hideMessage(report.getTargetId());
                case REVIEW -> reviewService.hide(report.getTargetId());
                case MEMBER -> { }
            }
        }
        if (accept && request.sanction()) {
            Long target = responsibleMember(report);
            if (target != null) {
                sanction(adminId, target, request.sanctionType(), "신고 처리: " + report.getReason(), report.getId());
            }
        }
        if (!accept && report.getTargetType() == com.bantting.moderation.model.ReportTargetType.POST) {
            // 기각된 신고 때문에 자동 숨김된 글이면 되살림
            postCommandService.setHidden(report.getTargetId(), false);
        }
        notificationService.notify(new Notice(NotificationType.REPORT_RESOLVED, List.of(report.getReporterId()),
                accept ? "신고하신 내용을 확인해 조치했어요." : "신고하신 내용을 검토했지만 조치 대상이 아니었어요.", null));
    }

    /** 단계적 제재. type이 없으면 이전 유효 제재 수로 다음 단계를 정함. */
    @Transactional
    public SanctionResponse sanction(Long adminId, Long memberId, @Nullable SanctionType type, String reason, @Nullable Long reportId) {
        SanctionType actual = type != null ? type : SanctionType.next(sanctionRepository.countByMemberIdAndRevokedAtIsNull(memberId));
        Instant now = clock.instant();
        Sanction sanction = sanctionRepository.save(Sanction.issue(memberId, actual, reason, reportId, adminId, now));
        switch (actual) {
            case WARNING -> { }
            case BAN -> memberCommandService.ban(memberId);
            default -> memberCommandService.suspendUntil(memberId, sanction.getEndsAt());
        }
        notificationService.notify(new Notice(NotificationType.SANCTIONED, List.of(memberId),
                actual.label() + " 조치를 받았어요. 사유: " + reason, "/me"));
        return SanctionResponse.from(sanction);
    }

    @Transactional
    public SanctionResponse sanctionByPublicId(Long adminId, UUID memberPublicId, @Nullable SanctionType type, String reason) {
        return sanction(adminId, memberQueryService.getIdByPublicId(memberPublicId), type, reason, null);
    }

    @Transactional
    public void revoke(Long sanctionId) {
        Sanction sanction = sanctionRepository.findById(sanctionId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        Instant now = clock.instant();
        sanction.revoke(now);
        boolean stillActive = sanctionRepository.findByMemberIdOrderByIdDesc(sanction.getMemberId()).stream()
                .anyMatch(s -> s.isActiveAt(now) && s.getType() != SanctionType.WARNING);
        if (!stillActive) {
            memberCommandService.liftSanction(sanction.getMemberId());
        }
    }

    @Transactional(readOnly = true)
    public List<SanctionResponse> history(UUID memberPublicId) {
        Long memberId = memberQueryService.getIdByPublicId(memberPublicId);
        return sanctionRepository.findByMemberIdOrderByIdDesc(memberId).stream().map(SanctionResponse::from).toList();
    }

    private @Nullable Long responsibleMember(Report report) {
        Map<String, Object> snap = json.read(report.getSnapshot(), new TypeReference<Map<String, Object>>() {});
        return switch (report.getTargetType()) {
            case MEMBER -> report.getTargetId();
            case POST -> asLong(snap.get("authorId"));
            case CHAT_MESSAGE -> asLong(snap.get("senderId"));
            case REVIEW -> asLong(snap.get("reviewerId"));
        };
    }

    private static @Nullable Long asLong(@Nullable Object value) {
        return value instanceof Number n ? n.longValue() : null;
    }
}
