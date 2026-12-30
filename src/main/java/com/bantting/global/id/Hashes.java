package com.bantting.global.id;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** 식별·키 용도의 SHA-256 (비밀번호 해시 아님 — 비밀번호는 PasswordEncoder). */
public final class Hashes {

    private Hashes() {}

    /** 앞 16바이트(32자 hex). Redis 키, 공개 핸들처럼 충돌만 피하면 되는 곳에 씀. */
    public static String shortSha256(String value) {
        return HexFormat.of().formatHex(sha256(value), 0, 16);
    }

    public static String sha256Hex(String value) {
        return HexFormat.of().formatHex(sha256(value));
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
