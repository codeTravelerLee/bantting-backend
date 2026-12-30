package com.bantting.post.repository;

import com.bantting.post.model.PostImage;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PostImageRepository extends JpaRepository<PostImage, Long> {

    List<PostImage> findByPostIdAndDeletedAtIsNullOrderBySortOrder(Long postId);

    /** 피드 카드 썸네일: 글마다 첫 장만 */
    @Query("""
            select i from PostImage i
            where i.postId in :postIds and i.deletedAt is null and i.sortOrder = (
                select min(j.sortOrder) from PostImage j where j.postId = i.postId and j.deletedAt is null)
            """)
    List<PostImage> findThumbnails(Collection<Long> postIds);

    List<PostImage> findByDeletedAtBefore(Instant before, Limit limit);
}
