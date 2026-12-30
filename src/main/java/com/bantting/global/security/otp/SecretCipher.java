package com.bantting.global.security.otp;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * TOTP 시크릿 암호화 (AES-256-GCM). 키는 Vault의 BANTTING_TOTP_ENCRYPTION_KEY(32바이트 base64).
 * DB가 유출돼도 키 없이는 OTP를 만들 수 없음. 형식: [12바이트 IV][암호문+태그]
 */
@Component
public class SecretCipher {

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public SecretCipher(@Value("${bantting.admin.totp-encryption-key:}") String base64Key) throws GeneralSecurityException {
        byte[] raw = base64Key.isBlank()
                // 로컬·테스트 기본값. qa/prod는 반드시 Vault 키를 넣음 (없으면 이 값이라 위험 — 배포 체크리스트)
                ? MessageDigest.getInstance("SHA-256").digest("bantting-local-only".getBytes(StandardCharsets.UTF_8))
                : Base64.getDecoder().decode(base64Key);
        this.key = new SecretKeySpec(raw, "AES");
    }

    public byte[] encrypt(byte[] plain) {
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] enc = cipher.doFinal(plain);
            return ByteBuffer.allocate(iv.length + enc.length).put(iv).put(enc).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] decrypt(byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, data, 0, 12));
            return cipher.doFinal(data, 12, data.length - 12);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
