-- 같은 학교의 여러 메일 도메인(skku.edu, g.skku.edu)에서 @ 앞부분이 같으면 같은 사람으로 봄.
-- V1은 이미 머지됐으므로 고치지 않고 새 마이그레이션으로 바꿈 (CLAUDE.md DB 규칙).

-- 1) 도메인 그룹: 같은 그룹의 도메인끼리는 @ 앞부분(로컬 파트)이 같은 계정임.
--    NULL이면 그 도메인은 다른 도메인과 묶이지 않음 (예: 교직원 도메인처럼 아이디 체계가 다른 경우).
ALTER TABLE school_email_domain
    ADD COLUMN local_part_group VARCHAR(30) NULL COMMENT '같은 값끼리 @ 앞부분이 같으면 같은 사람' AFTER domain;

UPDATE school_email_domain d
    JOIN school s ON s.id = d.school_id
SET d.local_part_group = 'skku'
WHERE s.code = 'skku' AND d.domain IN ('skku.edu', 'g.skku.edu');

-- 2) 회원의 계정 키: "{그룹}:{로컬파트}" 또는 그룹이 없으면 "{로컬파트}@{도메인}". +태그는 뗌.
--    중복 가입 판정은 이제 메일이 아니라 이 키로 함. 탈퇴하면 NULL (school_email과 같이).
ALTER TABLE member
    ADD COLUMN school_account_key VARCHAR(100) NULL COMMENT '학교 안에서 한 사람 = 한 키' AFTER school_email;

UPDATE member SET school_account_key = school_email WHERE school_email IS NOT NULL;

ALTER TABLE member
    ADD UNIQUE KEY uk_member_school_account_key (school_id, school_account_key);

-- 3) 탈퇴 보관에도 키를 남김. 그래야 제재 중 탈퇴한 사람이 다른 도메인 메일로 돌아오는 걸 막음.
ALTER TABLE withdrawn_member_retention
    ADD COLUMN school_id BIGINT NULL AFTER former_member_id,
    ADD COLUMN school_account_key VARCHAR(100) NULL AFTER school_email,
    ADD KEY idx_withdrawn_member_retention_account (school_id, school_account_key);
