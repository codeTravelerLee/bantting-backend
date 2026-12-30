package com.bantting.post.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 공구반띵: 대량구매·단체복. 단가 × 수량. 단체복은 사이즈 같은 옵션을 고름. */
@Getter
@Entity
@Table(name = "post_groupbuy")
@DiscriminatorValue("GROUPBUY")
@PrimaryKeyJoinColumn(name = "post_id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupbuyPost extends Post {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GroupbuyKind kind;

    @Column(name = "product_name", nullable = false, length = 100)
    private String productName;

    @Column(name = "product_url", length = 500)
    private @Nullable String productUrl;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "target_quantity", nullable = false)
    private int targetQuantity;

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<GroupbuyOption> options = new ArrayList<>();

    public static GroupbuyPost create(
            UUID publicId, Long schoolId, Long campusId, Long authorId, String title, String body, Place place,
            Instant deadlineAt, int paymentDueMinutes, GroupbuyKind kind, String productName, @Nullable String productUrl,
            long unitPrice, int targetQuantity, List<String> optionLabels) {
        GroupbuyPost post = new GroupbuyPost();
        post.init(publicId, schoolId, campusId, authorId, title, body, place, deadlineAt, paymentDueMinutes);
        post.kind = kind;
        post.edit(productName, productUrl, unitPrice, targetQuantity);
        for (int i = 0; i < optionLabels.size(); i++) {
            post.options.add(new GroupbuyOption(post, optionLabels.get(i), i));
        }
        return post;
    }

    public void edit(String productName, @Nullable String productUrl, long unitPrice, int targetQuantity) {
        this.productName = productName;
        this.productUrl = productUrl;
        this.unitPrice = unitPrice;
        this.targetQuantity = targetQuantity;
    }

    public @Nullable GroupbuyOption findOption(String label) {
        return options.stream().filter(o -> o.getLabel().equals(label)).findFirst().orElse(null);
    }

    @Override
    public boolean collectsPayment() {
        return true;
    }

    @Override
    public @Nullable Integer capacity() {
        return null;
    }
}
