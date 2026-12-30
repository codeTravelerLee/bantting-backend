package com.bantting.member.dto;

import com.bantting.member.model.MemberPaymentMethod;
import com.bantting.member.model.PaymentMethodType;

/** @param transferUrl 참여자가 "송금하기"를 누르면 열 주소 */
public record PaymentMethodResponse(PaymentMethodType type, String value, String transferUrl) {

    public static PaymentMethodResponse from(MemberPaymentMethod m) {
        return new PaymentMethodResponse(m.getType(), m.getValue(), m.getType().transferUrl(m.getValue()));
    }
}
