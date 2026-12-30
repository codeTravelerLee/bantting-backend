package com.bantting;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** 컨텍스트 기동, Flyway 마이그레이션, 엔티티 매핑 검증(ddl-auto=validate), 공개 API를 한 번에 확인함. */
@IntegrationTest
class BanttingApplicationIT {

    @Autowired
    MockMvc mockMvc;

    @Test
    void 성균관대_캠퍼스와_만남장소를_조회한다() throws Exception {
        mockMvc.perform(get("/api/v1/schools/skku/campuses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("hssc"))
                .andExpect(jsonPath("$[0].meetingPlaces").isNotEmpty());
    }

    @Test
    void 없는_학교는_404와_오류코드를_준다() throws Exception {
        mockMvc.perform(get("/api/v1/schools/nope/campuses"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SCHOOL_NOT_FOUND"));
    }

    @Test
    void 인증이_필요한_API는_401을_준다() throws Exception {
        mockMvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
    }
}
