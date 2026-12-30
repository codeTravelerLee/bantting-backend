package com.bantting.moderation.dto;

import com.bantting.moderation.model.SanctionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record SanctionRequest(@Nullable SanctionType type, @NotBlank @Size(max = 500) String reason) {}
