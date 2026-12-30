package com.bantting.member.service;

/**
 * member가 다른 기능(post)의 상태를 알아야 할 때 쓰는 질문들. 구현은 post 기능에 있음 —
 * member가 post를 직접 부르면 post → member → post 순환이 생겨서 인터페이스를 여기 둠 (의존성 역전).
 */
public interface MemberGuards {

    /** 방장으로서 입금을 받는 중(마감 후 완료 전)인 반띵이 있는지. 있으면 송금 수단을 못 바꿈 (TR-05). */
    boolean isCollectingPayment(Long memberId);

    /** 끝나지 않은 반띵(모집 중·입금 중)에 방장이나 참여자로 있는지. 있으면 탈퇴 불가. */
    boolean hasActiveParticipation(Long memberId);
}
