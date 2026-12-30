-- 첫 약관 버전. 문서 URL은 도메인·법무 검토 후 확정함.
-- 바꿀 때는 이 파일을 고치지 말고 새 버전 행을 넣는 V 파일을 추가함.
INSERT INTO terms (type, version, content_url, is_required, effective_at, created_at, updated_at) VALUES
  ('SERVICE',                    '2026-12-01', 'https://bantting.example/terms/service/2026-12-01',    TRUE,  '2026-12-01 00:00:00.000000', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  ('PRIVACY_COLLECTION',         '2026-12-01', 'https://bantting.example/terms/privacy/2026-12-01',    TRUE,  '2026-12-01 00:00:00.000000', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  ('RETENTION_AFTER_WITHDRAWAL', '2026-12-01', 'https://bantting.example/terms/retention/2026-12-01',  TRUE,  '2026-12-01 00:00:00.000000', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
  ('GENDER_OPTIONAL',            '2026-12-01', 'https://bantting.example/terms/gender/2026-12-01',     FALSE, '2026-12-01 00:00:00.000000', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));
