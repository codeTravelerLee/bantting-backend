package com.bantting.member.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

/** 차단. 차단하면 서로의 글이 피드에 안 보이고 서로의 반띵에 참여할 수 없음. */
@Getter
@Entity
@Table(name = "member_block")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberBlock implements Persistable<MemberBlock.Key> {

    @EmbeddedId
    private Key id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private transient boolean isNew;

    public static MemberBlock of(Long blockerId, Long blockedId, Instant now) {
        MemberBlock block = new MemberBlock();
        block.id = new Key(blockerId, blockedId);
        block.createdAt = now;
        block.isNew = true;
        return block;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @Embeddable
    public record Key(@Column(name = "blocker_id") Long blockerId, @Column(name = "blocked_id") Long blockedId)
            implements Serializable {}
}
