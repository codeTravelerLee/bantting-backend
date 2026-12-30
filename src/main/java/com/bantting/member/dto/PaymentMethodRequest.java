package com.bantting.member.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param ownerConfirmed "본인 명의입니다" 체크. 체크해야 저장됨 */
public record PaymentMethodRequest(@NotBlank @Size(max = 255) String value, @AssertTrue(message = "본인 명의인지 확인해 주세요.") boolean ownerConfirmed) {}
