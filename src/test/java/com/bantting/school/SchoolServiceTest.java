package com.bantting.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.school.dto.CampusResponse;
import com.bantting.school.model.Campus;
import com.bantting.school.model.MeetingPlace;
import com.bantting.school.model.School;
import com.bantting.school.repository.CampusRepository;
import com.bantting.school.repository.MeetingPlaceRepository;
import com.bantting.school.repository.SchoolRepository;
import com.bantting.school.service.SchoolService;
import com.bantting.support.fixture.SchoolFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SchoolServiceTest {

    @Mock
    SchoolRepository schoolRepository;

    @Mock
    CampusRepository campusRepository;

    @Mock
    MeetingPlaceRepository meetingPlaceRepository;

    @InjectMocks
    SchoolService schoolService;

    @Test
    void 캠퍼스별로_만남장소를_묶어준다() {
        School skku = SchoolFixture.school(1L, "skku");
        Campus hssc = SchoolFixture.campus(10L, skku, "hssc");
        Campus nsc = SchoolFixture.campus(20L, skku, "nsc");
        MeetingPlace gate = SchoolFixture.meetingPlace(100L, hssc, "정문");

        given(schoolRepository.findByCode("skku")).willReturn(Optional.of(skku));
        given(campusRepository.findBySchoolIdOrderBySortOrder(1L)).willReturn(List.of(hssc, nsc));
        given(meetingPlaceRepository.findByCampusIdInAndActiveTrueOrderBySortOrder(anyCollection()))
                .willReturn(List.of(gate));

        List<CampusResponse> result = schoolService.getCampuses("skku");

        assertThat(result).extracting(CampusResponse::code).containsExactly("hssc", "nsc");
        assertThat(result.get(0).meetingPlaces()).hasSize(1);
        assertThat(result.get(1).meetingPlaces()).isEmpty();
    }

    @Test
    void 운영중이_아닌_학교는_찾을_수_없다() {
        given(schoolRepository.findByCode("closed"))
                .willReturn(Optional.of(SchoolFixture.closedSchool(2L, "closed")));

        assertThatThrownBy(() -> schoolService.getCampuses("closed"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.SCHOOL_NOT_FOUND);
    }
}
