package com.bantting.post.model;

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

@Getter
@Entity
@Table(name = "groupbuy_option")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupbuyOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    private GroupbuyPost post;

    @Column(nullable = false, length = 30)
    private String label;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    GroupbuyOption(GroupbuyPost post, String label, int sortOrder) {
        this.post = post;
        this.label = label;
        this.sortOrder = sortOrder;
    }
}
