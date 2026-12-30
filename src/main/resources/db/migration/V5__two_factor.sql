-- 2단계 인증(인증 앱 OTP)을 모든 회원이 선택해서 켤 수 있게 함.
-- 시크릿 컬럼(totp_secret_enc)은 원래 관리자 전용이었음. 이미 등록한 관리자는 켜진 것으로 봄.
ALTER TABLE member
    ADD COLUMN totp_enabled_at DATETIME(6) NULL COMMENT '2단계 인증을 켠 시각. NULL이면 꺼짐' AFTER totp_secret_enc,
    MODIFY COLUMN totp_secret_enc VARBINARY(255) NULL COMMENT '인증 앱 OTP 시크릿, AES-GCM';

UPDATE member SET totp_enabled_at = updated_at WHERE totp_secret_enc IS NOT NULL;

-- 휴대폰을 잃어버렸을 때 쓰는 일회용 복구 코드. 원문은 켤 때 한 번만 보여주고 해시만 저장함.
CREATE TABLE member_recovery_code (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL,
    code_hash   CHAR(64)    NOT NULL COMMENT 'SHA-256 hex (코드 자체가 50비트 이상 무작위라 느린 해시가 필요 없다)',
    used_at     DATETIME(6) NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_recovery_code (member_id, code_hash),
    CONSTRAINT fk_member_recovery_code_member FOREIGN KEY (member_id) REFERENCES member (id)
);
