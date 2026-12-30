package com.bantting.member.dto;

import com.bantting.member.model.Member;
import java.util.UUID;

/** 다른 사람에게 보이는 최소 정보 (글 작성자, 참여자, 채팅 보낸 사람). 메일은 절대 넣지 않음. */
public record MemberSummary(UUID id, String nickname) {

    public static final MemberSummary WITHDRAWN = new MemberSummary(new UUID(0, 0), "탈퇴한 회원");

    public static MemberSummary from(Member member) {
        return new MemberSummary(member.getPublicId(), member.getNickname());
    }
}
