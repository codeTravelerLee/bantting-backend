package com.bantting.member.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.member.dto.PaymentMethodResponse;
import com.bantting.member.dto.PaymentMethodSaveResponse;
import com.bantting.member.model.MemberPaymentMethod;
import com.bantting.member.model.PaymentMethodType;
import com.bantting.member.repository.MemberPaymentMethodRepository;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentMethodService {

    private final MemberPaymentMethodRepository repository;
    private final ObjectProvider<MemberGuards> guards;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<PaymentMethodResponse> list(Long memberId) {
        return repository.findByMemberIdOrderByType(memberId).stream().map(PaymentMethodResponse::from).toList();
    }

    @Transactional
    public PaymentMethodSaveResponse save(Long memberId, String typeName, String rawValue) {
        PaymentMethodType type = parse(typeName);
        String value = rawValue.strip();
        if (type == PaymentMethodType.TOSS) {
            value = value.replaceFirst("^https?://toss\\.me/", "").toLowerCase(Locale.ROOT);
        }
        if (!type.accepts(value)) {
            throw new BusinessException(ErrorCode.PAYMENT_LINK_INVALID);
        }
        requireNotCollecting(memberId);
        String finalValue = value;
        MemberPaymentMethod method = repository.findByMemberIdAndType(memberId, type)
                .map(m -> {
                    m.change(finalValue, clock.instant());
                    return m;
                })
                .orElseGet(() -> repository.save(MemberPaymentMethod.register(memberId, type, finalValue, clock.instant())));
        boolean shared = repository.existsByTypeAndValueAndMemberIdNot(type, value, memberId);
        return new PaymentMethodSaveResponse(PaymentMethodResponse.from(method), shared);
    }

    @Transactional
    public void delete(Long memberId, String typeName) {
        requireNotCollecting(memberId);
        repository.findByMemberIdAndType(memberId, parse(typeName)).ifPresent(repository::delete);
    }

    /** 입금 단계 중 링크 바꿔치기 방지 (TR-05): 참여자가 이미 본 링크와 다른 곳으로 돈이 가면 안 됨. */
    private void requireNotCollecting(Long memberId) {
        MemberGuards guard = guards.getIfAvailable();
        if (guard != null && guard.isCollectingPayment(memberId)) {
            throw new BusinessException(ErrorCode.PAYMENT_LINK_LOCKED);
        }
    }

    private static PaymentMethodType parse(String typeName) {
        try {
            return PaymentMethodType.valueOf(typeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.PAYMENT_LINK_INVALID);
        }
    }
}
