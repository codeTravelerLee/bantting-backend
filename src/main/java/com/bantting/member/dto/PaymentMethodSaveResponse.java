package com.bantting.member.dto;

/** @param sharedWithOthers 다른 계정에도 같은 링크가 등록돼 있음 (경고만, 막지는 않음 — 가족 계정 등) */
public record PaymentMethodSaveResponse(PaymentMethodResponse method, boolean sharedWithOthers) {}
