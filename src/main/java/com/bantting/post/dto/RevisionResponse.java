package com.bantting.post.dto;

import java.time.Instant;
import java.util.List;

public record RevisionResponse(List<FieldChange> changes, Instant respondUntil) {

    public record FieldChange(String field, String before, String after) {}
}
