-- 성균관대학교 초기 데이터. 좌표는 대략값이라 출시 전 관리자 화면에서 보정함.
SET @now = UTC_TIMESTAMP(6);

INSERT INTO school (code, name, short_name, status, created_at, updated_at)
VALUES ('skku', '성균관대학교', '성대', 'ACTIVE', @now, @now);
SET @skku = LAST_INSERT_ID();

INSERT INTO school_email_domain (school_id, domain, created_at, updated_at)
VALUES (@skku, 'skku.edu', @now, @now),
       (@skku, 'g.skku.edu', @now, @now);

INSERT INTO campus (school_id, code, name, short_name, center_lat, center_lng, sort_order, created_at, updated_at)
VALUES (@skku, 'hssc', '인문사회과학캠퍼스', '명륜', 37.587400, 126.993000, 1, @now, @now);
SET @hssc = LAST_INSERT_ID();

INSERT INTO campus (school_id, code, name, short_name, center_lat, center_lng, sort_order, created_at, updated_at)
VALUES (@skku, 'nsc', '자연과학캠퍼스', '율전', 37.293900, 126.974600, 2, @now, @now);
SET @nsc = LAST_INSERT_ID();

INSERT INTO meeting_place (campus_id, name, lat, lng, sort_order, created_at, updated_at)
VALUES (@hssc, '정문',            37.585300, 126.996400, 1, @now, @now),
       (@hssc, '600주년기념관 앞', 37.586700, 126.994800, 2, @now, @now),
       (@hssc, '경영관 앞',        37.587900, 126.993600, 3, @now, @now),
       (@hssc, '법학관 앞',        37.588300, 126.992800, 4, @now, @now),
       (@hssc, '학생회관 앞',      37.587600, 126.993900, 5, @now, @now),
       (@nsc,  '정문',            37.290900, 126.974200, 1, @now, @now),
       (@nsc,  '삼성학술정보관 앞', 37.293700, 126.975300, 2, @now, @now),
       (@nsc,  '제2공학관 앞',     37.294600, 126.976600, 3, @now, @now),
       (@nsc,  '기숙사 인관 앞',   37.296300, 126.972800, 4, @now, @now),
       (@nsc,  '학생회관 앞',      37.294100, 126.973900, 5, @now, @now);
