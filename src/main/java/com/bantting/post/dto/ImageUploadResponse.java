package com.bantting.post.dto;

import java.time.Instant;

/** 이 주소로 PUT (Content-Type 헤더를 요청한 값 그대로). 올린 뒤 key를 글쓰기·수정 요청의 imageKeys에 넣음. */
public record ImageUploadResponse(String key, String uploadUrl, Instant expiresAt) {}
