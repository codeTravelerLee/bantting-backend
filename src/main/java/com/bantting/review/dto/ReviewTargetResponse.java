package com.bantting.review.dto;

import com.bantting.member.dto.MemberSummary;

/** 이 반띵에서 내가 후기를 쓸 수 있는 사람과 이미 썼는지 */
public record ReviewTargetResponse(MemberSummary member, boolean written) {}
