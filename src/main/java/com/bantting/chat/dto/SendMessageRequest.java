package com.bantting.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record SendMessageRequest(@NotBlank @Size(max = 1000) String content, @Nullable @Size(max = 36) String clientMessageId) {}
