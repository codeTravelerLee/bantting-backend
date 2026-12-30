package com.bantting.auth.model;

import com.bantting.global.id.Hashes;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 복구 코드 만들기·정규화. 헷갈리는 글자(0 O 1 I L)를 뺀 31자에서 10자 → 약 50비트. 표시는 5-5로 끊음. */
public final class RecoveryCodes {

    public static final int COUNT = 10;
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private RecoveryCodes() {}

    public static List<String> generate() {
        List<String> codes = new ArrayList<>(COUNT);
        for (int i = 0; i < COUNT; i++) {
            StringBuilder sb = new StringBuilder(LENGTH + 1);
            for (int j = 0; j < LENGTH; j++) {
                if (j == LENGTH / 2) {
                    sb.append('-');
                }
                sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            codes.add(sb.toString());
        }
        return codes;
    }

    /** 사용자가 소문자·공백·하이픈을 섞어 입력해도 같은 코드로 봄 */
    public static String normalize(String input) {
        return input.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    public static boolean looksLikeRecoveryCode(String input) {
        return normalize(input).length() == LENGTH;
    }

    public static String hash(String input) {
        return Hashes.sha256Hex(normalize(input));
    }
}
