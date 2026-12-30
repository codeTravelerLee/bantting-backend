package com.bantting.content.repository;

import com.bantting.content.model.PartnerStore;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PartnerStoreRepository extends JpaRepository<PartnerStore, Long> {

    @Query("""
            select p from PartnerStore p where p.active = true and p.startsAt <= :now and (p.endsAt is null or p.endsAt > :now)
            order by p.name
            """)
    List<PartnerStore> findLive(Instant now);
}
