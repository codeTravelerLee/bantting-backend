package com.bantting.post.dto;

import com.bantting.post.model.RemovedReason;
import jakarta.validation.constraints.NotNull;

public record OwnerActionRequest(@NotNull RemovedReason reason) {}
