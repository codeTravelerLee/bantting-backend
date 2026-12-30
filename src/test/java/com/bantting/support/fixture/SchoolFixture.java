package com.bantting.support.fixture;

import com.bantting.school.model.Campus;
import com.bantting.school.model.MeetingPlace;
import com.bantting.school.model.School;
import com.bantting.school.model.SchoolStatus;
import java.math.BigDecimal;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 테스트용 엔티티 생성기 (TS-08). 엔티티에 테스트 전용 setter나 생성자를 만들지 않으려고 리플렉션을 씀.
 * 도메인 생성 메서드가 생기면 그걸 우선 씀.
 */
public final class SchoolFixture {

    private SchoolFixture() {}

    public static School school(Long id, String code) {
        return build(School.class, id, "code", code, "name", code + " 대학교", "shortName", code, "status", SchoolStatus.ACTIVE);
    }

    public static School closedSchool(Long id, String code) {
        return build(School.class, id, "code", code, "name", code, "shortName", code, "status", SchoolStatus.CLOSED);
    }

    public static Campus campus(Long id, School school, String code) {
        return build(Campus.class, id,
                "school", school, "code", code, "name", code + " 캠퍼스", "shortName", code,
                "centerLat", new BigDecimal("37.587400"), "centerLng", new BigDecimal("126.993000"));
    }

    public static MeetingPlace meetingPlace(Long id, Campus campus, String name) {
        return build(MeetingPlace.class, id,
                "campus", campus, "name", name, "active", true,
                "lat", new BigDecimal("37.587400"), "lng", new BigDecimal("126.993000"));
    }

    private static <T> T build(Class<T> type, Long id, Object... fieldValues) {
        T entity = BeanUtils.instantiateClass(type);
        ReflectionTestUtils.setField(entity, "id", id);
        for (int i = 0; i < fieldValues.length; i += 2) {
            ReflectionTestUtils.setField(entity, (String) fieldValues[i], fieldValues[i + 1]);
        }
        return entity;
    }
}
