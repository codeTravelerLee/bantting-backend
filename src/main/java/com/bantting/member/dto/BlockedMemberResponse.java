package com.bantting.member.dto;

import java.time.Instant;
import java.util.UUID;

public record BlockedMemberResponse(UUID id, String nickname, Instant blockedAt) {}
