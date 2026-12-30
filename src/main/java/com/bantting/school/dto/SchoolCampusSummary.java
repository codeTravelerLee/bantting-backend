package com.bantting.school.dto;

import com.bantting.school.model.Campus;

/** 회원 정보 화면 등에 붙이는 학교·캠퍼스 이름. */
public record SchoolCampusSummary(String schoolCode, String schoolName, String campusCode, String campusShortName) {

    public static SchoolCampusSummary from(Campus campus) {
        return new SchoolCampusSummary(
                campus.getSchool().getCode(), campus.getSchool().getShortName(), campus.getCode(), campus.getShortName());
    }
}
