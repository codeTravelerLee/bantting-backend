package com.bantting.auth.dto;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.member.dto.MemberResponse;

public record SignupResult(MemberPrincipal principal, MemberResponse member) {}
