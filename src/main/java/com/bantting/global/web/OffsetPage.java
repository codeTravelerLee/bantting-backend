package com.bantting.global.web;

import java.util.List;
import org.springframework.data.domain.Page;

/** 관리자 화면용 오프셋 페이지 (BE-12: 총 개수가 필요한 곳) */
public record OffsetPage<T>(List<T> items, int page, int size, long total) {

    public static <T> OffsetPage<T> of(Page<T> page) {
        return new OffsetPage<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
