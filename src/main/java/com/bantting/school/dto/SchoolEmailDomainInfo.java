package com.bantting.school.dto;

import com.bantting.school.model.SchoolEmailDomain;
import org.jspecify.annotations.Nullable;

/** 메일 도메인으로 찾은 학교와, 그 도메인의 계정 묶음 규칙. */
public record SchoolEmailDomainInfo(SchoolSummary school, @Nullable String localPartGroup) {

    public static SchoolEmailDomainInfo from(SchoolEmailDomain domain) {
        return new SchoolEmailDomainInfo(SchoolSummary.from(domain.getSchool()), domain.getLocalPartGroup());
    }
}
