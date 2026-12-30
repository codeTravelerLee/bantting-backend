package com.bantting.post.dto;

/** 사진 한 장. url은 서명된 읽기 주소라 몇 시간 뒤 만료됨 — 저장해 두지 말고 매번 받아 씀. */
public record ImageResponse(String key, String url, int width, int height) {}
