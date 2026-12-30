package com.bantting.global.web;

import java.util.List;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/** 피드·채팅용 커서 페이지 (BE-12). nextCursor가 null이면 끝. 커서는 서버만 해석하는 불투명 문자열임. */
public record CursorPage<T>(List<T> items, @Nullable String nextCursor) {

    /** size+1개를 읽어 와서 넘치면 다음 페이지가 있다고 봄 (COUNT 쿼리 없이). */
    public static <E, T> CursorPage<T> of(List<E> fetched, int size, Function<E, T> mapper, Function<E, String> cursorOf) {
        boolean hasNext = fetched.size() > size;
        List<E> page = hasNext ? fetched.subList(0, size) : fetched;
        String next = hasNext ? cursorOf.apply(page.get(page.size() - 1)) : null;
        return new CursorPage<>(page.stream().map(mapper).toList(), next);
    }
}
