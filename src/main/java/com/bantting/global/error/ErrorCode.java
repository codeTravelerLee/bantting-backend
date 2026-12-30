package com.bantting.global.error;

import org.springframework.http.HttpStatus;

/**
 * 모든 업무 오류 코드. 프론트는 {@code code}로 분기하고 문구는 i18n 키로 관리함 (PR-09).
 * 새 코드는 기능 접두사를 붙임 (예: POST_FULL, PARTICIPATION_ALREADY_JOINED).
 */
public enum ErrorCode {
    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않아요."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없어요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요."),
    CONFLICT(HttpStatus.CONFLICT, "요청이 현재 상태와 맞지 않아요."),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많아요. 잠시 후 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 발생했어요."),

    // 학교
    SCHOOL_NOT_FOUND(HttpStatus.NOT_FOUND, "지원하지 않는 학교예요."),
    SCHOOL_EMAIL_UNSUPPORTED(HttpStatus.BAD_REQUEST, "아직 지원하지 않는 학교 메일이에요."),
    CAMPUS_NOT_FOUND(HttpStatus.BAD_REQUEST, "캠퍼스를 다시 골라 주세요."),

    // 메일 인증
    VERIFICATION_COOLDOWN(HttpStatus.TOO_MANY_REQUESTS, "인증번호는 1분에 한 번만 보낼 수 있어요."),
    VERIFICATION_DAILY_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "오늘은 인증번호를 더 보낼 수 없어요. 내일 다시 시도해 주세요."),
    VERIFICATION_EXPIRED(HttpStatus.BAD_REQUEST, "인증번호가 만료됐어요. 다시 받아 주세요."),
    VERIFICATION_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증번호가 맞지 않아요."),
    VERIFICATION_TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "여러 번 틀려서 인증번호가 무효가 됐어요. 다시 받아 주세요."),
    VERIFICATION_TOKEN_INVALID(HttpStatus.BAD_REQUEST, "인증이 만료됐어요. 메일 인증부터 다시 해 주세요."),

    // 회원
    MEMBER_EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 가입된 계정이 있어요. 같은 아이디의 다른 학교 메일로 가입했을 수 있어요."),
    MEMBER_NICKNAME_DUPLICATED(HttpStatus.CONFLICT, "이미 쓰고 있는 닉네임이에요."),
    PASSWORD_COMPROMISED(HttpStatus.BAD_REQUEST, "유출된 적 있는 비밀번호예요. 다른 비밀번호를 써 주세요."),
    REQUIRED_TERMS_NOT_AGREED(HttpStatus.BAD_REQUEST, "필수 약관에 모두 동의해 주세요."),
    GENDER_CONSENT_REQUIRED(HttpStatus.BAD_REQUEST, "성별을 입력하려면 선택 동의가 필요해요."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없어요."),

    // 로그인·세션
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "메일 또는 비밀번호가 맞지 않아요."),
    LOGIN_LOCKED(HttpStatus.LOCKED, "로그인을 여러 번 실패해서 15분 동안 잠겼어요. 비밀번호 찾기를 이용해 주세요."),
    LOGIN_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "로그인 시도가 너무 많아요. 잠시 후 다시 시도해 주세요."),
    LOGIN_PASSWORD_NOT_SET(HttpStatus.BAD_REQUEST, "소셜 로그인으로 가입한 계정이에요. 구글이나 카카오로 로그인해 주세요."),
    MEMBER_BANNED(HttpStatus.FORBIDDEN, "이용이 제한된 계정이에요."),
    REAUTH_REQUIRED(HttpStatus.FORBIDDEN, "보안을 위해 비밀번호를 한 번 더 입력해 주세요."),
    // 401이 아니라 400: 프론트는 401을 "로그아웃됨"으로 처리하므로, 로그인 중 비밀번호 확인 실패와 구분함
    REAUTH_PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "비밀번호가 맞지 않아요."),
    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "이미 로그아웃된 기기예요."),

    // 소셜 로그인
    TWO_FACTOR_ALREADY_ENABLED(HttpStatus.CONFLICT, "이미 2단계 인증이 켜져 있어요."),
    TWO_FACTOR_NOT_ENABLED(HttpStatus.CONFLICT, "2단계 인증이 꺼져 있어요."),
    TWO_FACTOR_SETUP_EXPIRED(HttpStatus.BAD_REQUEST, "설정 시간이 지났어요. 처음부터 다시 해 주세요."),
    TWO_FACTOR_CODE_INVALID(HttpStatus.BAD_REQUEST, "인증 코드가 맞지 않아요. 인증 앱의 최신 코드를 입력해 주세요."),
    TWO_FACTOR_REQUIRED_FOR_ROLE(HttpStatus.FORBIDDEN, "관리자 계정은 2단계 인증을 끌 수 없어요."),
    MFA_LOGIN_EXPIRED(HttpStatus.BAD_REQUEST, "인증 시간이 지났어요. 다시 로그인해 주세요."),
    MFA_TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "코드를 여러 번 틀렸어요. 잠시 후 다시 로그인해 주세요."),
    SOCIAL_PROVIDER_UNSUPPORTED(HttpStatus.BAD_REQUEST, "지원하지 않는 로그인 방법이에요."),
    SOCIAL_ALREADY_LINKED(HttpStatus.CONFLICT, "이 소셜 계정은 이미 다른 반띵 계정에 연결돼 있어요."),
    SOCIAL_ACCOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "연결된 소셜 계정과 달라요. 연결해 둔 계정으로 확인해 주세요."),
    SOCIAL_LOGIN_FAILED(HttpStatus.BAD_REQUEST, "소셜 로그인에 실패했어요. 다시 시도해 주세요."),
    PASSWORD_REQUIRED(HttpStatus.BAD_REQUEST, "비밀번호를 입력해 주세요."),
    LAST_LOGIN_METHOD(HttpStatus.BAD_REQUEST, "로그인 방법이 하나는 남아 있어야 해요."),

    // 회원 상태·프로필
    MEMBER_SUSPENDED(HttpStatus.FORBIDDEN, "이용이 정지된 기간이에요."),
    REVERIFY_REQUIRED(HttpStatus.FORBIDDEN, "학기가 바뀌었어요. 학교 메일로 다시 인증해 주세요."),
    NICKNAME_CHANGE_TOO_SOON(HttpStatus.BAD_REQUEST, "닉네임은 30일에 한 번 바꿀 수 있어요."),
    PAYMENT_LINK_INVALID(HttpStatus.BAD_REQUEST, "송금 링크 형식이 올바르지 않아요."),
    PAYMENT_LINK_LOCKED(HttpStatus.CONFLICT, "입금받는 중인 반띵이 있어서 지금은 송금 수단을 바꿀 수 없어요."),
    MEMBER_HAS_ACTIVE_POSTS(HttpStatus.CONFLICT, "진행 중인 반띵이 있어서 탈퇴할 수 없어요. 마무리한 뒤 다시 시도해 주세요."),
    REJOIN_NOT_ALLOWED(HttpStatus.FORBIDDEN, "탈퇴 후 30일이 지나야 다시 가입할 수 있어요."),
    BLOCK_SELF(HttpStatus.BAD_REQUEST, "자기 자신은 차단할 수 없어요."),
    EMAIL_CODE_INVALID(HttpStatus.BAD_REQUEST, "인증번호가 맞지 않거나 만료됐어요."),

    // 반띵 글
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "글을 찾을 수 없어요."),
    POST_NOT_OPEN(HttpStatus.CONFLICT, "모집이 끝난 반띵이에요."),
    POST_INVALID_STATE(HttpStatus.CONFLICT, "지금 상태에서는 할 수 없어요."),
    POST_FULL(HttpStatus.CONFLICT, "자리가 다 찼어요."),
    POST_HOST_ONLY(HttpStatus.FORBIDDEN, "방장만 할 수 있어요."),
    POST_DEADLINE_INVALID(HttpStatus.BAD_REQUEST, "마감 시간을 다시 정해 주세요."),
    POST_PAYMENT_DUE_INVALID(HttpStatus.BAD_REQUEST, "입금 기한이 허용 범위를 벗어났어요."),
    POST_NEW_HOST_LIMIT(HttpStatus.BAD_REQUEST, "반띵을 3번 완료하기 전까지는 1인당 10만원까지만 모을 수 있어요."),
    POST_DETAILS_INVALID(HttpStatus.BAD_REQUEST, "카테고리 정보를 다시 확인해 주세요."),
    POST_PAYMENT_METHOD_REQUIRED(HttpStatus.BAD_REQUEST, "돈을 모으는 반띵은 송금 수단을 먼저 등록해야 해요."),
    PARTICIPATION_NOT_FOUND(HttpStatus.NOT_FOUND, "참여하지 않은 반띵이에요."),
    PARTICIPATION_ALREADY_JOINED(HttpStatus.CONFLICT, "이미 참여한 반띵이에요."),
    PARTICIPATION_HOST_CANNOT_LEAVE(HttpStatus.BAD_REQUEST, "방장은 나갈 수 없어요. 반띵을 취소해 주세요."),
    PARTICIPATION_BLOCKED(HttpStatus.FORBIDDEN, "참여할 수 없는 반띵이에요."),
    PARTICIPATION_GENDER_MISMATCH(HttpStatus.FORBIDDEN, "같은 성별만 참여할 수 있는 한끼반띵이에요."),
    PARTICIPATION_INPUT_INVALID(HttpStatus.BAD_REQUEST, "참여 정보를 다시 확인해 주세요."),
    POST_IMAGE_INVALID(HttpStatus.BAD_REQUEST, "사진을 다시 올려 주세요."),
    POST_IMAGE_TOO_MANY(HttpStatus.BAD_REQUEST, "사진은 5장까지 올릴 수 있어요."),
    POST_IMAGE_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "사진을 너무 많이 올렸어요. 잠시 후 다시 시도해 주세요."),
    PAYMENT_NOT_ALL_CONFIRMED(HttpStatus.CONFLICT, "모든 참여자의 입금을 확인해야 완료할 수 있어요."),

    // 채팅·후기·신고·관리
    CHAT_FORBIDDEN(HttpStatus.FORBIDDEN, "참여한 사람만 채팅할 수 있어요."),
    REVIEW_NOT_ALLOWED(HttpStatus.FORBIDDEN, "함께 반띵을 완료한 사람에게만 후기를 남길 수 있어요."),
    REVIEW_DUPLICATED(HttpStatus.CONFLICT, "이미 후기를 남겼어요."),
    REPORT_DUPLICATED(HttpStatus.CONFLICT, "이미 신고했어요."),
    REPORT_TARGET_NOT_FOUND(HttpStatus.NOT_FOUND, "신고할 대상을 찾을 수 없어요."),
    ADMIN_IP_FORBIDDEN(HttpStatus.FORBIDDEN, "허용되지 않은 위치예요."),
    ADMIN_TOTP_REQUIRED(HttpStatus.FORBIDDEN, "OTP 인증이 필요해요."),
    ADMIN_TOTP_INVALID(HttpStatus.BAD_REQUEST, "OTP 코드가 맞지 않아요.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
