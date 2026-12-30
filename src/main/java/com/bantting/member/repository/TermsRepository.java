package com.bantting.member.repository;

import com.bantting.member.model.Terms;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TermsRepository extends JpaRepository<Terms, Long> {

    List<Terms> findByEffectiveAtLessThanEqual(Instant now);
}
