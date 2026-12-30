package com.bantting.school.repository;

import com.bantting.school.model.Campus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CampusRepository extends JpaRepository<Campus, Long> {

    List<Campus> findBySchoolIdOrderBySortOrder(Long schoolId);

    Optional<Campus> findBySchoolIdAndCode(Long schoolId, String code);

    @Query("select c from Campus c join fetch c.school where c.id = :id")
    Optional<Campus> findWithSchoolById(Long id);
}
