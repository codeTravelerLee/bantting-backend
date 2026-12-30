package com.bantting.auth;

import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;

import java.util.List;
import org.springframework.restdocs.payload.FieldDescriptor;

/** 여러 문서 테스트가 같이 쓰는 MemberResponse 필드 설명. */
final class MemberDocs {

    private MemberDocs() {}

    static List<FieldDescriptor> memberResponse() {
        return memberResponse("");
    }

    /** @param prefix 다른 객체 안에 들어 있을 때 (예: "me.") */
    static List<FieldDescriptor> memberResponse(String prefix) {
        return List.of(
                fieldWithPath(prefix + "id").description("회원 공개 ID (UUIDv7)"),
                fieldWithPath(prefix + "nickname").description("닉네임"),
                fieldWithPath(prefix + "email").description("학교 메일 (본인에게만)"),
                fieldWithPath(prefix + "role").description("USER, MODERATOR, ADMIN"),
                fieldWithPath(prefix + "school.schoolCode").description("학교 코드"),
                fieldWithPath(prefix + "school.schoolName").description("학교 짧은 이름"),
                fieldWithPath(prefix + "school.campusCode").description("캠퍼스 코드"),
                fieldWithPath(prefix + "school.campusShortName").description("캠퍼스 짧은 이름"),
                fieldWithPath(prefix + "reverifyRequired").description("학기 재인증 기한이 지났는지"));
    }
}
