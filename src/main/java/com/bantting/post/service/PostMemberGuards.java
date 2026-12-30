package com.bantting.post.service;

import com.bantting.member.service.MemberGuards;
import com.bantting.post.repository.ParticipationRepository;
import com.bantting.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** member 기능의 질문(MemberGuards)에 post 기능이 답함. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostMemberGuards implements MemberGuards {

    private final PostRepository postRepository;
    private final ParticipationRepository participationRepository;

    @Override
    public boolean isCollectingPayment(Long memberId) {
        return postRepository.isCollectingPayment(memberId);
    }

    @Override
    public boolean hasActiveParticipation(Long memberId) {
        return participationRepository.hasActive(memberId);
    }
}
