package com.bantting.moderation.service;

import com.bantting.chat.service.ChatService;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.json.JsonCodec;
import com.bantting.member.service.MemberQueryService;
import com.bantting.moderation.dto.ReportRequest;
import com.bantting.moderation.model.Report;
import com.bantting.moderation.model.ReportStatus;
import com.bantting.moderation.model.ReportTargetType;
import com.bantting.moderation.repository.ReportRepository;
import com.bantting.post.service.PostCommandService;
import com.bantting.post.service.PostQueryService;
import com.bantting.review.service.ReviewService;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 신고 접수. 같은 대상을 한 사람이 두 번 신고할 수 없고, 글은 서로 다른 3명이 신고하면 자동 숨김 (TR-07). */
@Service
@RequiredArgsConstructor
public class ReportService {

    static final long AUTO_HIDE_THRESHOLD = 3;

    private final ReportRepository repository;
    private final MemberQueryService memberQueryService;
    private final PostQueryService postQueryService;
    private final PostCommandService postCommandService;
    private final ChatService chatService;
    private final ReviewService reviewService;
    private final JsonCodec json;

    @Transactional
    public void report(Long reporterId, ReportRequest request) {
        Target target = resolve(reporterId, request);
        if (target.memberId() != null && target.memberId().equals(reporterId)) {
            throw new BusinessException(ErrorCode.REPORT_TARGET_NOT_FOUND);
        }
        if (repository.existsByReporterIdAndTargetTypeAndTargetId(reporterId, request.targetType(), target.id())) {
            throw new BusinessException(ErrorCode.REPORT_DUPLICATED);
        }
        try {
            repository.saveAndFlush(Report.open(reporterId, request.targetType(), target.id(), request.reason(),
                    request.detail(), json.write(target.snapshot())));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.REPORT_DUPLICATED);
        }
        if (request.targetType() == ReportTargetType.POST
                && repository.countByTargetTypeAndTargetIdAndStatus(ReportTargetType.POST, target.id(), ReportStatus.OPEN) >= AUTO_HIDE_THRESHOLD) {
            postCommandService.setHidden(target.id(), true);
        }
    }

    private Target resolve(Long reporterId, ReportRequest r) {
        try {
            return switch (r.targetType()) {
                case POST -> {
                    var access = postQueryService.access(UUID.fromString(r.targetId()), reporterId);
                    yield new Target(access.postId(), access.hostId(), postQueryService.snapshot(access.postId()));
                }
                case MEMBER -> {
                    Long id = memberQueryService.getIdByPublicId(UUID.fromString(r.targetId()));
                    yield new Target(id, id, Map.of("nickname", memberQueryService.getSummaries(java.util.List.of(id)).get(id).nickname()));
                }
                case CHAT_MESSAGE -> {
                    Long id = Long.valueOf(r.targetId());
                    Map<String, Object> snap = chatService.snapshotForReport(reporterId, id);
                    if (snap == null) {
                        throw new BusinessException(ErrorCode.REPORT_TARGET_NOT_FOUND);
                    }
                    yield new Target(id, chatService.senderOf(id), snap);
                }
                case REVIEW -> {
                    Long id = Long.valueOf(r.targetId());
                    Map<String, Object> snap = reviewService.snapshot(id);
                    if (snap == null) {
                        throw new BusinessException(ErrorCode.REPORT_TARGET_NOT_FOUND);
                    }
                    yield new Target(id, reviewService.authorOf(id), snap);
                }
            };
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.REPORT_TARGET_NOT_FOUND);
        }
    }

    /** @param memberId 대상의 책임자 (글 작성자, 메시지 보낸 사람 등) — 제재 대상 */
    record Target(Long id, Long memberId, Map<String, Object> snapshot) {}
}
