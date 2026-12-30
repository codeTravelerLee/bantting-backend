package com.bantting.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReauthenticateRequest(@NotBlank @Size(max = 64) String password) {}
