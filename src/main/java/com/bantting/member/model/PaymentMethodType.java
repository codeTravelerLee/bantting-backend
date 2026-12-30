package com.bantting.member.model;

import java.util.regex.Pattern;

/**
 * 송금 수단. 반띵은 돈을 받지 않고, 참여자가 방장의 송금 화면을 직접 엶 (SC-08).
 * 카카오페이: "내 송금코드" 링크, 토스: toss.me 아이디.
 */
public enum PaymentMethodType {
    KAKAOPAY(Pattern.compile("^https://qr\\.kakaopay\\.com/[A-Za-z0-9]{6,64}$")),
    TOSS(Pattern.compile("^[a-z0-9_.]{2,30}$"));

    private final Pattern format;

    PaymentMethodType(Pattern format) {
        this.format = format;
    }

    public boolean accepts(String value) {
        return format.matcher(value).matches();
    }

    /** 참여자가 누르는 송금 화면 주소 */
    public String transferUrl(String value) {
        return this == KAKAOPAY ? value : "https://toss.me/" + value;
    }
}
