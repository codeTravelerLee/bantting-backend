package com.bantting.member.repository;

import com.bantting.member.model.MemberPaymentMethod;
import com.bantting.member.model.PaymentMethodType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberPaymentMethodRepository extends JpaRepository<MemberPaymentMethod, Long> {

    List<MemberPaymentMethod> findByMemberIdOrderByType(Long memberId);

    Optional<MemberPaymentMethod> findByMemberIdAndType(Long memberId, PaymentMethodType type);

    boolean existsByTypeAndValueAndMemberIdNot(PaymentMethodType type, String value, Long memberId);

    void deleteByMemberId(Long memberId);
}
