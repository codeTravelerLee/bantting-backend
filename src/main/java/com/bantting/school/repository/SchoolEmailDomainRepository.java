package com.bantting.school.repository;

import com.bantting.school.model.SchoolEmailDomain;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SchoolEmailDomainRepository extends JpaRepository<SchoolEmailDomain, Long> {

    @Query("select d from SchoolEmailDomain d join fetch d.school where d.domain = :domain")
    Optional<SchoolEmailDomain> findWithSchoolByDomain(String domain);
}
