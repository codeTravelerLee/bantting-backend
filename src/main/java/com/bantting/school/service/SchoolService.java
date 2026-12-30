package com.bantting.school.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.school.dto.CampusResponse;
import com.bantting.school.dto.MeetingPlaceResponse;
import com.bantting.school.dto.SchoolCampusSummary;
import com.bantting.school.dto.SchoolEmailDomainInfo;
import com.bantting.school.model.Campus;
import com.bantting.school.model.MeetingPlace;
import com.bantting.school.model.School;
import com.bantting.school.repository.CampusRepository;
import com.bantting.school.repository.MeetingPlaceRepository;
import com.bantting.school.repository.SchoolEmailDomainRepository;
import com.bantting.school.repository.SchoolRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SchoolService {

    private final SchoolRepository schoolRepository;
    private final CampusRepository campusRepository;
    private final MeetingPlaceRepository meetingPlaceRepository;
    private final SchoolEmailDomainRepository schoolEmailDomainRepository;

    /** 캠퍼스와 기본 만남 장소. 지도 초기 중심과 장소 선택 목록에 씀. */
    public List<CampusResponse> getCampuses(String schoolCode) {
        School school = schoolRepository
                .findByCode(schoolCode)
                .filter(School::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHOOL_NOT_FOUND));

        List<Campus> campuses = campusRepository.findBySchoolIdOrderBySortOrder(school.getId());
        List<Long> campusIds = campuses.stream().map(Campus::getId).toList();
        Map<Long, List<MeetingPlaceResponse>> placesByCampus =
                meetingPlaceRepository.findByCampusIdInAndActiveTrueOrderBySortOrder(campusIds).stream()
                        .collect(Collectors.groupingBy(
                                (MeetingPlace place) -> place.getCampus().getId(),
                                Collectors.mapping(MeetingPlaceResponse::from, Collectors.toList())));

        return campuses.stream()
                .map(campus -> CampusResponse.of(campus, placesByCampus.getOrDefault(campus.getId(), List.of())))
                .toList();
    }

    /** 메일 도메인이 정확히 일치하는 운영 중인 학교. 하위 도메인은 따로 등록해야 함 (AU-21). */
    public Optional<SchoolEmailDomainInfo> findByEmailDomain(String domain) {
        return schoolEmailDomainRepository
                .findWithSchoolByDomain(domain)
                .filter(d -> d.getSchool().isActive())
                .map(SchoolEmailDomainInfo::from);
    }

    public SchoolCampusSummary describeCampus(Long campusId) {
        return campusRepository
                .findWithSchoolById(campusId)
                .map(SchoolCampusSummary::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.CAMPUS_NOT_FOUND));
    }

    public Long getCampusId(Long schoolId, String campusCode) {
        return campusRepository
                .findBySchoolIdAndCode(schoolId, campusCode)
                .map(Campus::getId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CAMPUS_NOT_FOUND));
    }
}
