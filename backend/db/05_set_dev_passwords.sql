-- 팀플랜 개발용 가상 회원에 실습용 비밀번호를 넣습니다 (사용자 결정 2026-12-29)
-- 화면에서 로그인(A1)해서 팀 화면·상태 변경을 확인하려고 씁니다. 개발용 DB(teamplan_dev)에만 실행합니다.
--
-- 실습용 비밀번호: teamplan2026 (회원 1~7 모두 같음, 실제 서비스에 쓰지 않는 값)
--   1 minji@example.com  김민지(팀 1 팀장)     2 seojun@example.com 이서준(팀 1 팀원)
--   3 haeun@example.com  박하은               4 doyun@example.com  최도윤
--   5 yuna@example.com   정유나               6 jiwoo@example.com  한지우(팀 1 탈퇴 → 410)
--   7 serin@example.com  오세린(팀 1 미참여 → 404)
-- 8 윤가람(이메일 미인증)은 넣지 않습니다. 미인증 화면(A3)은 새로 가입한 회원으로 확인합니다.
--
-- 해시는 백엔드와 같은 Spring Security BCryptPasswordEncoder로 만든 값입니다(평문은 저장하지 않음).
-- 아직 비밀번호가 없는 행('!NO_LOGIN')만 바꿉니다. 다시 실행해도 이미 바뀐 행은 그대로이고, 삭제는 하지 않습니다.
--
--   mysql -u root -p --default-character-set=utf8mb4 teamplan_dev < 05_set_dev_passwords.sql
UPDATE users
SET password_hash = '$2a$10$uDO2AMEGyGHK4uHiefdveOLtWgDtEuBFLK1c1sJCve6wSbtA.TLJO',
    updated_at    = NOW()
WHERE id IN (1, 2, 3, 4, 5, 6, 7)
  AND password_hash = '!NO_LOGIN';

SELECT id, email, display_name, password_hash <> '!NO_LOGIN' AS can_login FROM users ORDER BY id;
