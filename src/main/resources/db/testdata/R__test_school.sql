-- local·qa 전용 테스트 학교 (EV-05). prod에서는 이 위치를 Flyway에 넣지 않음.
-- 반복 실행되므로 멱등하게 작성함.
SET @now = UTC_TIMESTAMP(6);

INSERT INTO school (code, name, short_name, status, created_at, updated_at)
VALUES ('test', '반띵테스트대학교', '테스트', 'ACTIVE', @now, @now)
ON DUPLICATE KEY UPDATE updated_at = @now;
SET @test = (SELECT id FROM school WHERE code = 'test');

-- 두 도메인이 같은 그룹: u1@test.bantting.kr 와 u1@alt.test.bantting.kr 는 같은 사람
INSERT INTO school_email_domain (school_id, domain, local_part_group, created_at, updated_at)
VALUES (@test, 'test.bantting.kr', 'test', @now, @now),
       (@test, 'alt.test.bantting.kr', 'test', @now, @now) AS new
ON DUPLICATE KEY UPDATE local_part_group = new.local_part_group, updated_at = @now;

INSERT INTO campus (school_id, code, name, short_name, center_lat, center_lng, sort_order, created_at, updated_at)
VALUES (@test, 'main', '본캠퍼스', '본캠', 37.587400, 126.993000, 1, @now, @now)
ON DUPLICATE KEY UPDATE updated_at = @now;
