package com.bantting.school.dto;

import com.bantting.school.model.School;

/** 다른 기능에 넘겨주는 학교 정보. 엔티티 대신 이걸 씀. */
public record SchoolSummary(Long id, String code, String name) {

    public static SchoolSummary from(School school) {
        return new SchoolSummary(school.getId(), school.getCode(), school.getName());
    }
}
