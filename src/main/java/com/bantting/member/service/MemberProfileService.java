package com.bantting.member.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.member.dto.BlockedMemberResponse;
import com.bantting.member.dto.MemberStatsView;
import com.bantting.member.dto.PublicProfileResponse;
import com.bantting.member.model.Member;
import com.bantting.member.model.MemberBlock;
import com.bantting.member.repository.MemberBlockRepository;
import com.bantting.member.repository.MemberRepository;
import com.bantting.member.repository.MemberStatsRepository;
import com.bantting.school.service.SchoolService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 다른 사람 프로필과 차단 */
@Service
@RequiredArgsConstructor
public class MemberProfileService {

    private final MemberRepository memberRepository;
    private final MemberStatsRepository statsRepository;
    private final MemberBlockRepository blockRepository;
    private final SchoolService schoolService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PublicProfileResponse getProfile(Long viewerId, UUID publicId) {
        Member member = findByPublicId(publicId);
        MemberStatsView stats = statsRepository.findById(member.getId()).map(MemberQueryService::toView)
                .orElse(new MemberStatsView(0, 0, 0, null));
        boolean blocked = blockRepository.existsById(new MemberBlock.Key(viewerId, member.getId()));
        return new PublicProfileResponse(
                member.getPublicId(), member.getNickname(),
                schoolService.describeCampus(member.getCampusId()).campusShortName(),
                stats.completedCount(), stats.hostedCount(), stats.reviewCount(), stats.ratingAverage(), blocked);
    }

    @Transactional
    public void block(Long blockerId, UUID targetPublicId) {
        Member target = findByPublicId(targetPublicId);
        if (target.getId().equals(blockerId)) {
            throw new BusinessException(ErrorCode.BLOCK_SELF);
        }
        MemberBlock.Key key = new MemberBlock.Key(blockerId, target.getId());
        if (!blockRepository.existsById(key)) {
            blockRepository.save(MemberBlock.of(blockerId, target.getId(), clock.instant()));
        }
    }

    @Transactional
    public void unblock(Long blockerId, UUID targetPublicId) {
        Member target = findByPublicId(targetPublicId);
        blockRepository.deleteById(new MemberBlock.Key(blockerId, target.getId()));
    }

    @Transactional(readOnly = true)
    public List<BlockedMemberResponse> listBlocked(Long blockerId) {
        List<MemberBlock> blocks = blockRepository.findByIdBlockerIdOrderByCreatedAtDesc(blockerId);
        Map<Long, Member> members = memberRepository.findByIdIn(blocks.stream().map(b -> b.getId().blockedId()).toList())
                .stream().collect(Collectors.toMap(Member::getId, Function.identity()));
        return blocks.stream()
                .filter(b -> members.containsKey(b.getId().blockedId()))
                .map(b -> {
                    Member m = members.get(b.getId().blockedId());
                    return new BlockedMemberResponse(m.getPublicId(), m.getNickname(), b.getCreatedAt());
                })
                .toList();
    }

    private Member findByPublicId(UUID publicId) {
        return memberRepository.findByPublicId(publicId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }
}
