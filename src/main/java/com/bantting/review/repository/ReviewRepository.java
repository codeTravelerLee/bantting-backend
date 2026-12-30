package com.bantting.review.repository;

import com.bantting.review.model.Review;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByPostIdAndReviewerIdAndRevieweeId(Long postId, Long reviewerId, Long revieweeId);

    List<Review> findByPostIdAndReviewerId(Long postId, Long reviewerId);

    @Query("select r from Review r where r.revieweeId = :revieweeId and r.hiddenAt is null and r.id < :before order by r.id desc")
    List<Review> findReceived(Long revieweeId, Long before, Limit limit);
}
