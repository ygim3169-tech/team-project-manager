-- A2. 로그인 유지용 Refresh 토큰 (docs/erd.md A2, architecture T1·T2)
-- 로그인 유지(F1-2 14일)를 명세대로 Refresh 쿠키로 만들면서 추가합니다 (사용자 결정 2026-12-29).
-- 토큰 원문은 저장하지 않고 SHA-256 해시(64자 16진수)만 저장합니다.
--
-- 테이블이 이미 있으면 아무것도 하지 않습니다(IF NOT EXISTS). 삭제(DROP) 문은 없습니다.
-- 개발용과 테스트용 DB에 모두 실행합니다.
--   mysql -u root -p --default-character-set=utf8mb4 teamplan_dev  < 06_create_refresh_token.sql
--   mysql -u root -p --default-character-set=utf8mb4 teamplan_test < 06_create_refresh_token.sql
-- PowerShell에서는 '<'를 쓸 수 없으므로 mysql에 접속한 뒤 source 명령으로 실행합니다.
CREATE TABLE IF NOT EXISTS refresh_token (
  id          BIGINT   NOT NULL AUTO_INCREMENT,
  user_id     BIGINT   NOT NULL,
  token_hash  CHAR(64) NOT NULL,
  expires_at  DATETIME NOT NULL,
  revoked_at  DATETIME NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_refresh_token_hash (token_hash),
  KEY idx_refresh_token_user (user_id, revoked_at),
  CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;
