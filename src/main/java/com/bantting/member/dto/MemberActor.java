package com.bantting.member.dto;

import com.bantting.member.model.Gender;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** 글쓰기·참여·채팅처럼 "행동"하려는 회원. requireCanAct가 정지·재인증을 통과한 사람에게만 줌. */
public record MemberActor(
        Long id, UUID publicId, String nickname, Long schoolId, Long campusId, @Nullable Gender gender, int completedCount) {}
