package com.bantting.school.repository;

import com.bantting.school.model.MeetingPlace;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingPlaceRepository extends JpaRepository<MeetingPlace, Long> {

    /** 캠퍼스 여러 개의 장소를 한 번에 읽어 N+1을 피함. */
    List<MeetingPlace> findByCampusIdInAndActiveTrueOrderBySortOrder(Collection<Long> campusIds);
}
