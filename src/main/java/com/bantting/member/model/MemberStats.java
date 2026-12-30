package com.bantting.member.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

/**
 * 신뢰 지표 집계. 리뷰·완료 때마다 COUNT 하지 않으려고 따로 둠.
 * PK를 직접 넣는 엔티티라 {@link Persistable}로 "새 엔티티"임을 알려 save()가 불필요한 SELECT(merge)를 하지 않게 함.
 */
@Getter
@Entity
@Table(name = "member_stats")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberStats extends BaseTimeEntity implements Persistable<Long> {

    @Id
    @Column(name = "member_id")
    private Long memberId;

    @Column(name = "completed_count", nullable = false)
    private int completedCount;

    @Column(name = "hosted_count", nullable = false)
    private int hostedCount;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    @Column(name = "rating_sum", nullable = false)
    private int ratingSum;

    public static MemberStats empty(Long memberId) {
        MemberStats stats = new MemberStats();
        stats.memberId = memberId;
        return stats;
    }

    @Override
    public Long getId() {
        return memberId;
    }

    @Override
    public boolean isNew() {
        return getCreatedAt() == null;
    }
}
