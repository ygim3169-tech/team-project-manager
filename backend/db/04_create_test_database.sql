-- 백엔드 테스트 전용 데이터베이스 (사용자 결정 2026-12-28)
-- 테스트는 실행할 때마다 이 DB의 데이터를 비우고 다시 넣습니다. 개발용 teamplan_dev와는 따로입니다.
-- 테이블은 이 파일 다음에 02_create_tables.sql을 teamplan_test에 실행해서 만듭니다.
--   mysql -u root -p --default-character-set=utf8mb4 < 04_create_test_database.sql
--   mysql -u root -p --default-character-set=utf8mb4 teamplan_test < 02_create_tables.sql
CREATE DATABASE IF NOT EXISTS teamplan_test
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;
