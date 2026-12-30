package com.bantting.school.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 학교 인증에 허용하는 이메일 도메인. 정확 일치만 허용함 (AU-21). */
@Getter
@Entity
@Table(name = "school_email_domain")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SchoolEmailDomain extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "school_id", nullable = false)
    private School school;

    @Column(nullable = false, length = 100)
    private String domain;

    /** 같은 그룹의 도메인끼리는 @ 앞부분이 같으면 같은 사람임. NULL이면 이 도메인만 따로. */
    @Column(name = "local_part_group", length = 30)
    private @Nullable String localPartGroup;
}
