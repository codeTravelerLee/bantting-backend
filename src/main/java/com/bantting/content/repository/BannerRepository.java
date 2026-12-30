package com.bantting.content.repository;

import com.bantting.content.model.Banner;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BannerRepository extends JpaRepository<Banner, Long> {

    @Query("""
            select b from Banner b where b.active = true and b.startsAt <= :now and (b.endsAt is null or b.endsAt > :now)
            order by b.sortOrder
            """)
    List<Banner> findLive(Instant now);
}
