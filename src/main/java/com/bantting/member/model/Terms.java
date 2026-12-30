package com.bantting.member.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 약관은 버전마다 새 행. 바뀌면 새 버전을 넣고 effective_at부터 적용됨. */
@Getter
@Entity
@Table(name = "terms")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Terms extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TermsType type;

    @Column(nullable = false, length = 20)
    private String version;

    @Column(name = "content_url", nullable = false, length = 500)
    private String contentUrl;

    @Column(name = "is_required", nullable = false)
    private boolean required;

    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;
}
