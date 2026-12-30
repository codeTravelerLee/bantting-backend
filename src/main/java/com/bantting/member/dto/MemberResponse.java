package com.bantting.member.dto;

import com.bantting.member.model.Member;
import com.bantting.member.model.MemberRole;
import com.bantting.school.dto.SchoolCampusSummary;
import java.util.UUID;

/** 본인에게 보여주는 내 정보. 다른 사람에게 보여줄 때는 이메일 없는 별도 DTO를 씀. */
public record MemberResponse(
        UUID id,
        String nickname,
        String email,
        MemberRole role,
        SchoolCampusSummary school,
        boolean reverifyRequired) {

    public static MemberResponse of(Member member, SchoolCampusSummary school, boolean reverifyRequired) {
        return new MemberResponse(
                member.getPublicId(),
                member.getNickname(),
                member.getSchoolEmail(),
                member.getRole(),
                school,
                reverifyRequired);
    }
}
