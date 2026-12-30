-- =====================================================================
-- 반띵 초기 스키마 (MySQL 8.x)
-- 규칙: snake_case 단수형, PK id(BIGINT), 외부 노출 id는 public_id(UUIDv7, BINARY(16)),
--       시각은 UTC DATETIME(6), 금액은 원 단위 BIGINT, enum은 VARCHAR.
-- 문자셋은 조직 MySQL 기본값을 따름. 반드시 utf8mb4여야 함(이모지).
-- =====================================================================

-- ---------------------------------------------------------------------
-- 학교
-- ---------------------------------------------------------------------
CREATE TABLE school (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(30)  NOT NULL COMMENT '예: skku',
    name        VARCHAR(100) NOT NULL,
    short_name  VARCHAR(30)  NOT NULL,
    status      VARCHAR(20)  NOT NULL COMMENT 'ACTIVE, PREPARING, CLOSED',
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_school_code (code)
);

CREATE TABLE school_email_domain (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    school_id   BIGINT       NOT NULL,
    domain      VARCHAR(100) NOT NULL COMMENT '정확 일치, 소문자',
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_school_email_domain_domain (domain),
    CONSTRAINT fk_school_email_domain_school FOREIGN KEY (school_id) REFERENCES school (id)
);

CREATE TABLE campus (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    school_id   BIGINT        NOT NULL,
    code        VARCHAR(30)   NOT NULL,
    name        VARCHAR(100)  NOT NULL,
    short_name  VARCHAR(30)   NOT NULL,
    center_lat  DECIMAL(9, 6) NOT NULL COMMENT '지도 초기 중심',
    center_lng  DECIMAL(9, 6) NOT NULL,
    sort_order  INT           NOT NULL DEFAULT 0,
    created_at  DATETIME(6)   NOT NULL,
    updated_at  DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_campus_school_code (school_id, code),
    CONSTRAINT fk_campus_school FOREIGN KEY (school_id) REFERENCES school (id)
);

-- 캠퍼스 기본 만남 장소: 우리가 직접 입력한 자체 데이터(카카오 검색 결과 아님)
CREATE TABLE meeting_place (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    campus_id   BIGINT        NOT NULL,
    name        VARCHAR(100)  NOT NULL,
    lat         DECIMAL(9, 6) NOT NULL,
    lng         DECIMAL(9, 6) NOT NULL,
    sort_order  INT           NOT NULL DEFAULT 0,
    is_active   BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6)   NOT NULL,
    updated_at  DATETIME(6)   NOT NULL,
    deleted_at  DATETIME(6)   NULL,
    PRIMARY KEY (id),
    KEY idx_meeting_place_campus (campus_id, is_active, sort_order),
    CONSTRAINT fk_meeting_place_campus FOREIGN KEY (campus_id) REFERENCES campus (id)
);

-- ---------------------------------------------------------------------
-- 회원
-- ---------------------------------------------------------------------
CREATE TABLE member (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    public_id            BINARY(16)   NOT NULL COMMENT 'UUIDv7',
    school_id            BIGINT       NOT NULL,
    campus_id            BIGINT       NOT NULL,
    school_email         VARCHAR(254) NULL COMMENT '정규화된 평문. 탈퇴 시 NULL(보관 테이블로 이동)',
    password_hash        VARCHAR(255) NULL COMMENT 'Argon2id. 소셜 전용 가입자는 NULL',
    nickname             VARCHAR(12)  NOT NULL,
    nickname_changed_at  DATETIME(6)  NULL,
    gender               VARCHAR(10)  NULL COMMENT '선택 동의. MALE, FEMALE. 자기 신고',
    role                 VARCHAR(20)  NOT NULL COMMENT 'USER, MODERATOR, ADMIN',
    status               VARCHAR(20)  NOT NULL COMMENT 'PENDING, ACTIVE, SUSPENDED, BANNED, WITHDRAWN',
    school_verified_at   DATETIME(6)  NULL,
    reverify_due_at      DATETIME(6)  NULL COMMENT '학기마다(6개월) 재인증 기한',
    totp_secret_enc      VARBINARY(255) NULL COMMENT 'MODERATOR/ADMIN 전용, AES-GCM',
    failed_login_count   INT          NOT NULL DEFAULT 0,
    locked_until         DATETIME(6)  NULL,
    last_login_at        DATETIME(6)  NULL,
    suspended_until      DATETIME(6)  NULL,
    withdrawn_at         DATETIME(6)  NULL,
    created_at           DATETIME(6)  NOT NULL,
    updated_at           DATETIME(6)  NOT NULL,
    deleted_at           DATETIME(6)  NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_public_id (public_id),
    UNIQUE KEY uk_member_school_email (school_email),
    UNIQUE KEY uk_member_school_nickname (school_id, nickname),
    KEY idx_member_status (status),
    CONSTRAINT fk_member_school FOREIGN KEY (school_id) REFERENCES school (id),
    CONSTRAINT fk_member_campus FOREIGN KEY (campus_id) REFERENCES campus (id)
);

-- 소셜 로그인 연결 (토큰은 저장하지 않음)
CREATE TABLE member_identity (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    member_id         BIGINT       NOT NULL,
    provider          VARCHAR(20)  NOT NULL COMMENT 'GOOGLE, KAKAO (나중에 APPLE)',
    provider_subject  VARCHAR(255) NOT NULL,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_identity_provider_subject (provider, provider_subject),
    UNIQUE KEY uk_member_identity_member_provider (member_id, provider),
    CONSTRAINT fk_member_identity_member FOREIGN KEY (member_id) REFERENCES member (id)
);

-- 송금 수단: 카카오페이 송금코드 링크, 토스 아이디
CREATE TABLE member_payment_method (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    member_id          BIGINT       NOT NULL,
    type               VARCHAR(20)  NOT NULL COMMENT 'KAKAOPAY, TOSS',
    value              VARCHAR(255) NOT NULL COMMENT 'https://qr.kakaopay.com/... 또는 toss.me 아이디',
    owner_confirmed_at DATETIME(6)  NOT NULL COMMENT '본인 명의 확인 동의 시각',
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_payment_method_member_type (member_id, type),
    KEY idx_member_payment_method_value (type, value) COMMENT '다른 계정의 같은 링크 경고용',
    CONSTRAINT fk_member_payment_method_member FOREIGN KEY (member_id) REFERENCES member (id)
);

CREATE TABLE member_stats (
    member_id        BIGINT      NOT NULL,
    completed_count  INT         NOT NULL DEFAULT 0,
    hosted_count     INT         NOT NULL DEFAULT 0,
    review_count     INT         NOT NULL DEFAULT 0,
    rating_sum       INT         NOT NULL DEFAULT 0 COMMENT '평균 = rating_sum / review_count',
    created_at       DATETIME(6) NOT NULL,
    updated_at       DATETIME(6) NOT NULL,
    PRIMARY KEY (member_id),
    CONSTRAINT fk_member_stats_member FOREIGN KEY (member_id) REFERENCES member (id)
);

CREATE TABLE member_block (
    blocker_id  BIGINT      NOT NULL,
    blocked_id  BIGINT      NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (blocker_id, blocked_id),
    KEY idx_member_block_blocked (blocked_id),
    CONSTRAINT fk_member_block_blocker FOREIGN KEY (blocker_id) REFERENCES member (id),
    CONSTRAINT fk_member_block_blocked FOREIGN KEY (blocked_id) REFERENCES member (id)
);

CREATE TABLE terms (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    type          VARCHAR(40)  NOT NULL COMMENT 'SERVICE, PRIVACY_COLLECTION, RETENTION_AFTER_WITHDRAWAL, GENDER_OPTIONAL',
    version       VARCHAR(20)  NOT NULL,
    content_url   VARCHAR(500) NOT NULL,
    is_required   BOOLEAN      NOT NULL,
    effective_at  DATETIME(6)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_terms_type_version (type, version)
);

CREATE TABLE member_terms_agreement (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    member_id     BIGINT      NOT NULL,
    terms_id      BIGINT      NOT NULL,
    agreed_at     DATETIME(6) NOT NULL,
    withdrawn_at  DATETIME(6) NULL COMMENT '선택 동의 철회',
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_terms_agreement (member_id, terms_id),
    CONSTRAINT fk_member_terms_agreement_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_member_terms_agreement_terms FOREIGN KEY (terms_id) REFERENCES terms (id)
);

-- 탈퇴 후 부정 이용 방지용 분리 보관 (1년, 스케줄러가 자동 파기). 접근은 ADMIN만
CREATE TABLE withdrawn_member_retention (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    former_member_id    BIGINT       NOT NULL,
    school_email        VARCHAR(254) NOT NULL,
    nickname            VARCHAR(12)  NOT NULL,
    sanction_summary    JSON         NULL,
    is_rejoin_blocked   BOOLEAN      NOT NULL COMMENT '정지 중 탈퇴 등 재가입 차단',
    rejoin_allowed_at   DATETIME(6)  NOT NULL COMMENT '기본 탈퇴 30일 후',
    retained_until      DATETIME(6)  NOT NULL,
    created_at          DATETIME(6)  NOT NULL,
    updated_at          DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_withdrawn_member_retention_email (school_email),
    KEY idx_withdrawn_member_retention_until (retained_until)
);

-- 접속 기록 (1년 보관)
CREATE TABLE login_history (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    member_id   BIGINT       NULL COMMENT '실패 시 미상일 수 있음',
    method      VARCHAR(20)  NOT NULL COMMENT 'PASSWORD, GOOGLE, KAKAO',
    result      VARCHAR(20)  NOT NULL COMMENT 'SUCCESS, FAILURE, LOCKED',
    ip          VARCHAR(45)  NOT NULL,
    user_agent  VARCHAR(500) NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_login_history_member (member_id, created_at),
    KEY idx_login_history_created (created_at)
);

-- ---------------------------------------------------------------------
-- 제휴·배너 (자체 광고)
-- ---------------------------------------------------------------------
CREATE TABLE partner_store (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    school_id       BIGINT        NOT NULL,
    campus_id       BIGINT        NULL,
    name            VARCHAR(100)  NOT NULL,
    kakao_place_id  VARCHAR(30)   NULL,
    benefit_text    VARCHAR(200)  NOT NULL,
    starts_at       DATETIME(6)   NOT NULL,
    ends_at         DATETIME(6)   NULL,
    is_active       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    KEY idx_partner_store_school (school_id, is_active),
    CONSTRAINT fk_partner_store_school FOREIGN KEY (school_id) REFERENCES school (id),
    CONSTRAINT fk_partner_store_campus FOREIGN KEY (campus_id) REFERENCES campus (id)
);

CREATE TABLE banner (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    school_id         BIGINT       NULL COMMENT 'NULL이면 전체',
    title             VARCHAR(100) NOT NULL,
    image_object_key  VARCHAR(300) NOT NULL,
    link_url          VARCHAR(500) NULL,
    starts_at         DATETIME(6)  NOT NULL,
    ends_at           DATETIME(6)  NULL,
    sort_order        INT          NOT NULL DEFAULT 0,
    is_active         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_banner_active (is_active, starts_at),
    CONSTRAINT fk_banner_school FOREIGN KEY (school_id) REFERENCES school (id)
);

-- ---------------------------------------------------------------------
-- 반띵 글 (공통 + 카테고리별 1:1, JPA @Inheritance(JOINED))
-- ---------------------------------------------------------------------
CREATE TABLE post (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    public_id            BINARY(16)    NOT NULL,
    school_id            BIGINT        NOT NULL,
    campus_id            BIGINT        NOT NULL,
    author_id            BIGINT        NOT NULL,
    category             VARCHAR(20)   NOT NULL COMMENT 'DELIVERY, SUBSCRIPTION, GROUPBUY, MEAL (JOINED 판별자)',
    status               VARCHAR(20)   NOT NULL COMMENT 'OPEN, CLOSED, DONE, CANCELLED',
    title                VARCHAR(40)   NOT NULL,
    body                 TEXT          NOT NULL,
    place_name           VARCHAR(100)  NOT NULL COMMENT '사용자가 확정한 이름',
    place_lat            DECIMAL(9, 6) NOT NULL COMMENT '사용자가 확정한 핀 좌표',
    place_lng            DECIMAL(9, 6) NOT NULL,
    place_source         VARCHAR(20)   NOT NULL COMMENT 'CAMPUS_PRESET, KAKAO_PLACE, CUSTOM_PIN',
    meeting_place_id     BIGINT        NULL,
    kakao_place_id       VARCHAR(30)   NULL COMMENT '상세는 실시간 조회(카카오 정책상 결과 저장 금지)',
    deadline_at          DATETIME(6)   NOT NULL,
    payment_due_minutes  INT           NULL COMMENT '마감 후 송금 기한. 한끼는 NULL',
    participant_count    INT           NOT NULL DEFAULT 0,
    current_amount       BIGINT        NOT NULL DEFAULT 0,
    current_quantity     INT           NOT NULL DEFAULT 0,
    hidden_at            DATETIME(6)   NULL COMMENT '신고 3건 자동 숨김 또는 운영자 숨김',
    closed_at            DATETIME(6)   NULL,
    done_at              DATETIME(6)   NULL,
    cancelled_at         DATETIME(6)   NULL,
    version              BIGINT        NOT NULL DEFAULT 0,
    created_at           DATETIME(6)   NOT NULL,
    updated_at           DATETIME(6)   NOT NULL,
    deleted_at           DATETIME(6)   NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_public_id (public_id),
    KEY idx_post_feed (campus_id, status, deadline_at),
    KEY idx_post_feed_category (campus_id, category, status, deadline_at),
    KEY idx_post_map (campus_id, status, place_lat, place_lng),
    KEY idx_post_author (author_id, status),
    KEY idx_post_deadline (status, deadline_at) COMMENT '마감 스케줄러',
    FULLTEXT KEY ft_post_title_body (title, body) WITH PARSER ngram,
    CONSTRAINT fk_post_school FOREIGN KEY (school_id) REFERENCES school (id),
    CONSTRAINT fk_post_campus FOREIGN KEY (campus_id) REFERENCES campus (id),
    CONSTRAINT fk_post_author FOREIGN KEY (author_id) REFERENCES member (id),
    CONSTRAINT fk_post_meeting_place FOREIGN KEY (meeting_place_id) REFERENCES meeting_place (id)
);

CREATE TABLE post_delivery (
    post_id           BIGINT       NOT NULL,
    store_name        VARCHAR(100) NOT NULL,
    store_kakao_place_id VARCHAR(30) NULL,
    partner_store_id  BIGINT       NULL,
    min_order_amount  BIGINT       NOT NULL,
    delivery_fee      BIGINT       NOT NULL,
    PRIMARY KEY (post_id),
    CONSTRAINT fk_post_delivery_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_post_delivery_partner FOREIGN KEY (partner_store_id) REFERENCES partner_store (id),
    CONSTRAINT ck_post_delivery_amount CHECK (min_order_amount > 0 AND delivery_fee >= 0)
);

CREATE TABLE post_subscription (
    post_id        BIGINT       NOT NULL,
    service_name   VARCHAR(50)  NOT NULL,
    plan_name      VARCHAR(50)  NOT NULL,
    monthly_price  BIGINT       NOT NULL,
    slots          INT          NOT NULL COMMENT '방장 포함 인원',
    PRIMARY KEY (post_id),
    CONSTRAINT fk_post_subscription_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT ck_post_subscription CHECK (monthly_price > 0 AND slots BETWEEN 2 AND 10)
);

CREATE TABLE post_groupbuy (
    post_id          BIGINT       NOT NULL,
    kind             VARCHAR(20)  NOT NULL COMMENT 'BULK, APPAREL',
    product_name     VARCHAR(100) NOT NULL,
    product_url      VARCHAR(500) NULL,
    unit_price       BIGINT       NOT NULL,
    target_quantity  INT          NOT NULL,
    PRIMARY KEY (post_id),
    CONSTRAINT fk_post_groupbuy_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT ck_post_groupbuy CHECK (unit_price > 0 AND target_quantity > 0)
);

CREATE TABLE groupbuy_option (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    post_id     BIGINT      NOT NULL,
    label       VARCHAR(30) NOT NULL COMMENT '예: S, M, L',
    sort_order  INT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_groupbuy_option_post_label (post_id, label),
    CONSTRAINT fk_groupbuy_option_post FOREIGN KEY (post_id) REFERENCES post_groupbuy (post_id)
);

CREATE TABLE post_meal (
    post_id                    BIGINT        NOT NULL,
    menu                       VARCHAR(100)  NOT NULL,
    restaurant_kakao_place_id  VARCHAR(30)   NULL,
    meal_at                    DATETIME(6)   NOT NULL,
    max_people                 INT           NOT NULL,
    same_gender_only           BOOLEAN       NOT NULL DEFAULT FALSE,
    host_gender                VARCHAR(10)   NULL COMMENT 'same_gender_only일 때 방장 성별 스냅샷',
    PRIMARY KEY (post_id),
    CONSTRAINT fk_post_meal_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT ck_post_meal CHECK (max_people BETWEEN 2 AND 10)
);

CREATE TABLE post_image (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    post_id     BIGINT       NOT NULL,
    object_key  VARCHAR(300) NOT NULL,
    width       INT          NOT NULL,
    height      INT          NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    deleted_at  DATETIME(6)  NULL COMMENT '30일 후 객체 삭제',
    PRIMARY KEY (id),
    KEY idx_post_image_post (post_id, sort_order),
    CONSTRAINT fk_post_image_post FOREIGN KEY (post_id) REFERENCES post (id)
);

-- 핵심 조건 변경 이력. 참여자는 participation.reconfirm_due_at 안에 계속/나가기를 선택
CREATE TABLE post_revision (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    post_id         BIGINT      NOT NULL,
    changed_fields  JSON        NOT NULL COMMENT '[{field, before, after}]',
    respond_until   DATETIME(6) NOT NULL,
    created_at      DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_post_revision_post (post_id, created_at),
    CONSTRAINT fk_post_revision_post FOREIGN KEY (post_id) REFERENCES post (id)
);

-- ---------------------------------------------------------------------
-- 참여·송금
-- ---------------------------------------------------------------------
CREATE TABLE participation (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    post_id             BIGINT       NOT NULL,
    member_id           BIGINT       NOT NULL,
    role                VARCHAR(10)  NOT NULL COMMENT 'HOST, MEMBER',
    status              VARCHAR(10)  NOT NULL COMMENT 'JOINED, LEFT, REMOVED',
    amount              BIGINT       NULL COMMENT '배달: 담은 금액',
    quantity            INT          NULL COMMENT '공구: 수량',
    groupbuy_option_id  BIGINT       NULL,
    owed_amount         BIGINT       NULL COMMENT '마감 시점 스냅샷',
    payment_state       VARCHAR(10)  NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID, SENT, CONFIRMED',
    sent_at             DATETIME(6)  NULL,
    confirmed_at        DATETIME(6)  NULL,
    reconfirm_due_at    DATETIME(6)  NULL COMMENT '글 핵심 조건 변경 후 재확인 기한',
    removed_reason      VARCHAR(30)  NULL COMMENT 'UNPAID, NO_RECONFIRM, HOST',
    joined_at           DATETIME(6)  NOT NULL,
    left_at             DATETIME(6)  NULL,
    created_at          DATETIME(6)  NOT NULL,
    updated_at          DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_participation_post_member (post_id, member_id),
    KEY idx_participation_member (member_id, status),
    KEY idx_participation_reconfirm (reconfirm_due_at),
    CONSTRAINT fk_participation_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_participation_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_participation_option FOREIGN KEY (groupbuy_option_id) REFERENCES groupbuy_option (id)
);

-- ---------------------------------------------------------------------
-- 채팅 (1년 보관)
-- ---------------------------------------------------------------------
CREATE TABLE chat_message (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    post_id            BIGINT        NOT NULL,
    sender_id          BIGINT        NULL COMMENT 'SYSTEM 메시지는 NULL',
    type               VARCHAR(10)   NOT NULL COMMENT 'TEXT, SYSTEM',
    content            VARCHAR(1000) NOT NULL COMMENT '사용자 메시지는 500자 제한(애플리케이션)',
    client_message_id  VARCHAR(36)   NULL COMMENT '중복 전송 제거용',
    created_at         DATETIME(6)   NOT NULL,
    deleted_at         DATETIME(6)   NULL,
    PRIMARY KEY (id),
    KEY idx_chat_message_post (post_id, id),
    UNIQUE KEY uk_chat_message_client (post_id, sender_id, client_message_id),
    CONSTRAINT fk_chat_message_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_chat_message_sender FOREIGN KEY (sender_id) REFERENCES member (id)
);

CREATE TABLE chat_read_cursor (
    post_id               BIGINT      NOT NULL,
    member_id             BIGINT      NOT NULL,
    last_read_message_id  BIGINT      NOT NULL,
    updated_at            DATETIME(6) NOT NULL,
    PRIMARY KEY (post_id, member_id),
    CONSTRAINT fk_chat_read_cursor_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_chat_read_cursor_member FOREIGN KEY (member_id) REFERENCES member (id)
);

-- ---------------------------------------------------------------------
-- 알림 (앱 안 알림함. 웹 푸시는 출시 후)
-- ---------------------------------------------------------------------
CREATE TABLE notification (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL,
    type        VARCHAR(40) NOT NULL,
    payload     JSON        NOT NULL,
    read_at     DATETIME(6) NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notification_member (member_id, id),
    CONSTRAINT fk_notification_member FOREIGN KEY (member_id) REFERENCES member (id)
);

CREATE TABLE notification_setting (
    member_id   BIGINT      NOT NULL,
    type        VARCHAR(40) NOT NULL,
    is_enabled  BOOLEAN     NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (member_id, type),
    CONSTRAINT fk_notification_setting_member FOREIGN KEY (member_id) REFERENCES member (id)
);

-- ---------------------------------------------------------------------
-- 신뢰: 후기, 신고, 제재
-- ---------------------------------------------------------------------
CREATE TABLE review (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    post_id      BIGINT       NOT NULL,
    reviewer_id  BIGINT       NOT NULL,
    reviewee_id  BIGINT       NOT NULL,
    rating       TINYINT      NOT NULL,
    comment      VARCHAR(500) NULL,
    tags         JSON         NULL COMMENT '["FAST_PAYMENT", ...]',
    edited_at    DATETIME(6)  NULL COMMENT '수정은 1회',
    reply        VARCHAR(300) NULL COMMENT '받은 사람 답글 1회',
    replied_at   DATETIME(6)  NULL,
    hidden_at    DATETIME(6)  NULL,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_review (post_id, reviewer_id, reviewee_id),
    KEY idx_review_reviewee (reviewee_id, created_at),
    CONSTRAINT fk_review_post FOREIGN KEY (post_id) REFERENCES post (id),
    CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES member (id),
    CONSTRAINT fk_review_reviewee FOREIGN KEY (reviewee_id) REFERENCES member (id),
    CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_review_not_self CHECK (reviewer_id <> reviewee_id)
);

-- 다형성 참조라 대상 FK는 걸지 않음. snapshot에 신고 당시 내용을 복사
CREATE TABLE report (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    reporter_id          BIGINT        NOT NULL,
    target_type          VARCHAR(20)   NOT NULL COMMENT 'POST, MEMBER, CHAT_MESSAGE, REVIEW',
    target_id            BIGINT        NOT NULL,
    reason               VARCHAR(30)   NOT NULL COMMENT 'UNPAID, HOST_RAN_OFF, FRAUD, ABUSE, ACCOUNT_SELLING, OTHER',
    detail               VARCHAR(1000) NULL,
    snapshot             JSON          NOT NULL,
    evidence_object_key  VARCHAR(300)  NULL COMMENT '송금 내역 캡처',
    status               VARCHAR(20)   NOT NULL COMMENT 'OPEN, RESOLVED, REJECTED',
    handled_by           BIGINT        NULL,
    handled_at           DATETIME(6)   NULL,
    resolution_note      VARCHAR(1000) NULL,
    created_at           DATETIME(6)   NOT NULL,
    updated_at           DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_once (reporter_id, target_type, target_id),
    KEY idx_report_target (target_type, target_id),
    KEY idx_report_status (status, created_at),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES member (id),
    CONSTRAINT fk_report_handler FOREIGN KEY (handled_by) REFERENCES member (id)
);

CREATE TABLE sanction (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    member_id   BIGINT       NOT NULL,
    type        VARCHAR(20)  NOT NULL COMMENT 'WARNING, SUSPENSION_7D, SUSPENSION_30D, BAN',
    reason      VARCHAR(500) NOT NULL,
    report_id   BIGINT       NULL,
    starts_at   DATETIME(6)  NOT NULL,
    ends_at     DATETIME(6)  NULL COMMENT 'BAN, WARNING은 NULL',
    created_by  BIGINT       NOT NULL,
    revoked_at  DATETIME(6)  NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_sanction_member (member_id, starts_at),
    CONSTRAINT fk_sanction_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_sanction_report FOREIGN KEY (report_id) REFERENCES report (id),
    CONSTRAINT fk_sanction_creator FOREIGN KEY (created_by) REFERENCES member (id)
);

-- 관리자·운영진 조치와 개인정보 열람 기록 (2년 보관)
CREATE TABLE admin_audit_log (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    actor_id     BIGINT      NOT NULL,
    action       VARCHAR(50) NOT NULL COMMENT '예: VIEW_CHAT, HIDE_POST, SANCTION, VIEW_EMAIL',
    target_type  VARCHAR(20) NOT NULL,
    target_id    BIGINT      NOT NULL,
    detail       JSON        NULL,
    ip           VARCHAR(45) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_admin_audit_log_actor (actor_id, created_at),
    KEY idx_admin_audit_log_target (target_type, target_id),
    CONSTRAINT fk_admin_audit_log_actor FOREIGN KEY (actor_id) REFERENCES member (id)
);

-- ---------------------------------------------------------------------
-- 운영
-- ---------------------------------------------------------------------
CREATE TABLE shedlock (
    name        VARCHAR(64)  NOT NULL,
    lock_until  TIMESTAMP(3) NOT NULL,
    locked_at   TIMESTAMP(3) NOT NULL,
    locked_by   VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
);
