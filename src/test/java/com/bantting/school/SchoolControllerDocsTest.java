package com.bantting.school;

import static com.epages.restdocs.apispec.MockMvcRestDocumentationWrapper.document;
import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.get;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.global.security.SecurityConfig;
import com.bantting.school.controller.SchoolController;
import com.bantting.school.dto.CampusResponse;
import com.bantting.school.dto.MeetingPlaceResponse;
import com.bantting.school.service.SchoolService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 컨트롤러 슬라이스 테스트이자 API 문서(OpenAPI 3)의 원천임 (BE-24). 문서 없는 API는 머지하지 않음. */
@WebMvcTest(SchoolController.class)
@AutoConfigureRestDocs
@Import(SecurityConfig.class)
class SchoolControllerDocsTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    SchoolService schoolService;

    @Test
    void 캠퍼스_목록() throws Exception {
        given(schoolService.getCampuses("skku"))
                .willReturn(List.of(new CampusResponse(
                        "hssc",
                        "인문사회과학캠퍼스",
                        "명륜",
                        new BigDecimal("37.587400"),
                        new BigDecimal("126.993000"),
                        List.of(new MeetingPlaceResponse(
                                1L, "정문", new BigDecimal("37.587400"), new BigDecimal("126.993000"))))));

        mockMvc.perform(get("/api/v1/schools/{schoolCode}/campuses", "skku"))
                .andExpect(status().isOk())
                .andDo(document(
                        "school-campuses",
                        pathParameters(parameterWithName("schoolCode").description("학교 코드 (예: skku)")),
                        responseFields(
                                fieldWithPath("[].code").description("캠퍼스 코드"),
                                fieldWithPath("[].name").description("캠퍼스 이름"),
                                fieldWithPath("[].shortName").description("짧은 이름"),
                                fieldWithPath("[].centerLat").description("지도 초기 중심 위도"),
                                fieldWithPath("[].centerLng").description("지도 초기 중심 경도"),
                                fieldWithPath("[].meetingPlaces[].id").description("만남 장소 ID"),
                                fieldWithPath("[].meetingPlaces[].name").description("만남 장소 이름"),
                                fieldWithPath("[].meetingPlaces[].lat").description("위도"),
                                fieldWithPath("[].meetingPlaces[].lng").description("경도"))));
    }
}
