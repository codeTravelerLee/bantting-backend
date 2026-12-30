package com.bantting.post.model;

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

/** 핵심 조건이 바뀐 기록. 참여자에게 "무엇이 바뀌었는지" 보여주고 재동의를 받음 (TR-08). */
@Getter
@Entity
@Table(name = "post_revision")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    /** [{"field":"deliveryFee","before":"3000","after":"4000"}] */
    @Column(name = "changed_fields", nullable = false, columnDefinition = "json")
    private String changedFields;

    @Column(name = "respond_until", nullable = false)
    private Instant respondUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static PostRevision of(Long postId, String changedFieldsJson, Instant respondUntil, Instant now) {
        PostRevision r = new PostRevision();
        r.postId = postId;
        r.changedFields = changedFieldsJson;
        r.respondUntil = respondUntil;
        r.createdAt = now;
        return r;
    }
}
