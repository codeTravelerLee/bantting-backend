package com.bantting.review.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** 별점 1~5 + 한 줄 + 태그. 작성 즉시 공개 (DB-10). 받은 사람은 답글을 한 번 달 수 있음. */
@Getter
@Entity
@Table(name = "review")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Column(name = "reviewee_id", nullable = false)
    private Long revieweeId;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false, columnDefinition = "TINYINT")
    private int rating;

    @Column(length = 500)
    private @Nullable String comment;

    @Column(columnDefinition = "json")
    private @Nullable String tags;

    @Column(length = 300)
    private @Nullable String reply;

    @Column(name = "replied_at")
    private @Nullable Instant repliedAt;

    @Column(name = "hidden_at")
    private @Nullable Instant hiddenAt;

    public static Review write(Long postId, Long reviewerId, Long revieweeId, int rating, @Nullable String comment, @Nullable String tagsJson) {
        Review r = new Review();
        r.postId = postId;
        r.reviewerId = reviewerId;
        r.revieweeId = revieweeId;
        r.rating = rating;
        r.comment = comment;
        r.tags = tagsJson;
        return r;
    }

    public void reply(String reply, Instant now) {
        this.reply = reply;
        this.repliedAt = now;
    }

    public void hide(Instant now) {
        this.hiddenAt = now;
    }
}
