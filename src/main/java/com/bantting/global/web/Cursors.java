package com.bantting.global.web;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.jspecify.annotations.Nullable;

/** "값1:값2" 를 URL-safe base64로. 클라이언트가 커서를 조작해도 형식 오류일 뿐 다른 데이터가 보이지 않음. */
public final class Cursors {

    private Cursors() {}

    public static String encode(Object... parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(':');
            }
            sb.append(parts[i]);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 숫자 커서. 숫자로 안 읽히면(조작된 커서) 500이 아니라 400으로 끝냄.
     * null이면 첫 페이지 → {@code whenAbsent}.
     */
    public static long[] decodeLongs(@Nullable String cursor, int expectedParts, long... whenAbsent) {
        if (cursor == null) {
            return whenAbsent;
        }
        String[] parts = decode(cursor, expectedParts);
        long[] values = new long[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                values[i] = Long.parseLong(parts[i]);
            }
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "잘못된 커서예요.");
        }
        return values;
    }

    public static String[] decode(String cursor, int expectedParts) {
        try {
            String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).split(":");
            if (parts.length != expectedParts) {
                throw new IllegalArgumentException();
            }
            return parts;
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "잘못된 커서예요.");
        }
    }
}
