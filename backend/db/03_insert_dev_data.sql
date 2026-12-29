-- 팀플랜 개발용 가상 데이터
-- 기준: backend의 DevDataInitializer(지금 메모리 저장소에 넣는 데이터)와 docs/erd.md 4장
--
-- ID를 직접 적어서 백엔드 가상 데이터와 같은 번호가 되게 합니다.
--   회원 1 김민지(팀 1 팀장)  2 이서준(팀 1 팀원, 지금 개발용 사용자)  3 박하은  4 최도윤  5 정유나
--        6 한지우(팀 1 탈퇴 → 410)  7 오세린(팀 2만 → 팀 1에서 404)  8 윤가람(이메일 미인증, 팀 없음)
--   팀   1 캡스톤 디자인 3조  2 다른 팀(오세린만)  3 삭제된 팀(김민지·이서준, 삭제됨 → 410)
--   업무 1~14 팀 1, 15 팀 2
--
-- 마감일과 시각은 실행한 시점(KST) 기준으로 계산합니다. 언제 실행해도 프로토타입과 같은
-- D-n·지연 표시가 나옵니다(프로토타입 기준일 2026-12-22 = 실행한 날).
-- 담당 요청(12시간)과 배정 제안(24시간)은 실행 시각부터 기한이 흐르므로, 그 뒤에는 기한이 지난 상태가 됩니다.
--
-- 이미 같은 ID의 행이 있으면 INSERT가 오류로 멈추고, 이 파일의 변경은 모두 취소됩니다(기존 데이터는 그대로).
-- 삭제(DELETE, TRUNCATE) 문은 넣지 않았습니다.
--
-- 비밀번호: 로그인 기능(인증 단계) 전이라 실제 비밀번호가 없습니다. password_hash에는
-- 로그인할 수 없는 표시 값('!NO_LOGIN')을 넣었고, 인증 단계에서 BCrypt 해시로 바꿉니다.
--
-- 개발용 DB에만 실행합니다(테스트 DB는 src/test/resources/db/reset-test-data.sql이 채웁니다).
--   mysql -u root -p --default-character-set=utf8mb4 teamplan_dev < 03_insert_dev_data.sql
SET time_zone = '+09:00';  -- 시각을 KST로 저장합니다(erd 0-1, architecture T9)

SET @now      = NOW();
SET @today    = CURDATE();
SET @long_ago = @now - INTERVAL 30 DAY;   -- 회원 가입·팀 생성 시각
SET @task_base = @now - INTERVAL 10 DAY;  -- 업무 등록 시각의 기준 (업무마다 1분씩 늦게)

START TRANSACTION;

-- ---------------------------------------------------------------
-- 회원 (users)
-- ---------------------------------------------------------------
INSERT INTO users (id, email, password_hash, display_name, email_verified_at, created_at, updated_at) VALUES
  (1, 'minji@example.com',      '!NO_LOGIN', '김민지', @long_ago, @long_ago, @long_ago),
  (2, 'seojun@example.com',     '!NO_LOGIN', '이서준', @long_ago, @long_ago, @long_ago),
  (3, 'haeun@example.com',      '!NO_LOGIN', '박하은', @long_ago, @long_ago, @long_ago),
  (4, 'doyun@example.com',      '!NO_LOGIN', '최도윤', @long_ago, @long_ago, @long_ago),
  (5, 'yuna@example.com',       '!NO_LOGIN', '정유나', @long_ago, @long_ago, @long_ago),
  (6, 'jiwoo@example.com',      '!NO_LOGIN', '한지우', @long_ago, @long_ago, @long_ago),
  (7, 'serin@example.com',      '!NO_LOGIN', '오세린', @long_ago, @long_ago, @long_ago),
  -- 권한 확인용: 이메일 미인증 계정(인증 단계의 403 EMAIL_NOT_VERIFIED). 어느 팀에도 없습니다.
  (8, 'unverified@example.com', '!NO_LOGIN', '윤가람', NULL,      @long_ago, @long_ago);

-- ---------------------------------------------------------------
-- 팀 (team)
-- ---------------------------------------------------------------
INSERT INTO team (id, name, capacity, leader_user_id, created_by, deleted_at, created_at, updated_at) VALUES
  (1, '캡스톤 디자인 3조', 6, 1, 1, NULL,                   @long_ago, @long_ago),
  (2, '다른 팀',           6, 7, 7, NULL,                   @long_ago, @long_ago),
  (3, '삭제된 팀',         6, 1, 1, @now - INTERVAL 1 DAY, @long_ago, @now - INTERVAL 1 DAY);

-- ---------------------------------------------------------------
-- 팀 참여 (team_member)
-- ---------------------------------------------------------------
INSERT INTO team_member (id, team_id, user_id, status, joined_at, left_at, rejoin_blocked) VALUES
  -- 팀 1: ACTIVE 5명(5 / 6명) + 탈퇴 1명
  (1, 1, 1, 'ACTIVE', @long_ago,                     NULL,                  FALSE),
  (2, 1, 2, 'ACTIVE', @long_ago + INTERVAL 1 HOUR,   NULL,                  FALSE),
  (3, 1, 3, 'ACTIVE', @long_ago + INTERVAL 2 HOUR,   NULL,                  FALSE),
  (4, 1, 4, 'ACTIVE', @long_ago + INTERVAL 3 HOUR,   NULL,                  FALSE),
  (5, 1, 5, 'ACTIVE', @long_ago + INTERVAL 4 HOUR,   NULL,                  FALSE),
  (6, 1, 6, 'LEFT',   @long_ago + INTERVAL 5 HOUR,   @now - INTERVAL 3 DAY, FALSE),
  -- 팀 2: 오세린만
  (7, 2, 7, 'ACTIVE', @long_ago,                     NULL,                  FALSE),
  -- 팀 3: 삭제된 팀
  (8, 3, 1, 'ACTIVE', @long_ago,                     NULL,                  FALSE),
  (9, 3, 2, 'ACTIVE', @long_ago,                     NULL,                  FALSE);

-- ---------------------------------------------------------------
-- 업무 (task)
-- status·unassigned는 아래 담당 배정으로 계산한 값입니다(F8):
--   담당 0명 → TODO·담당자 없음 / 전원 TODO → TODO / 전원 DONE → DONE / 그 밖 → IN_PROGRESS
-- ---------------------------------------------------------------
INSERT INTO task (id, team_id, title, description, due_date, status, unassigned, created_by, created_at, updated_at) VALUES
  -- ② 이서준의 내 업무
  ( 1, 1, '인터뷰 질문지 작성',         NULL, @today,                    'IN_PROGRESS', FALSE, 1, @task_base + INTERVAL  1 MINUTE, @task_base + INTERVAL  1 MINUTE),
  ( 2, 1, '자료 조사 보고서',           NULL, @today + INTERVAL  2 DAY,  'IN_PROGRESS', FALSE, 1, @task_base + INTERVAL  2 MINUTE, @task_base + INTERVAL  2 MINUTE),
  ( 3, 1, '설문 문항 정리',             NULL, @today + INTERVAL  6 DAY,  'TODO',        FALSE, 1, @task_base + INTERVAL  3 MINUTE, @task_base + INTERVAL  3 MINUTE),
  ( 4, 1, '발표 자료 목차',             NULL, @today + INTERVAL  8 DAY,  'DONE',        FALSE, 1, @task_base + INTERVAL  4 MINUTE, @task_base + INTERVAL  4 MINUTE),
  -- ③ 담당자 없는 업무
  ( 5, 1, '중간 발표 리허설 일정 잡기', NULL, @today + INTERVAL  4 DAY,  'TODO',        TRUE,  1, @task_base + INTERVAL  5 MINUTE, @task_base + INTERVAL  5 MINUTE),
  ( 6, 1, '참고 문헌 정리',             NULL, @today + INTERVAL  7 DAY,  'TODO',        TRUE,  1, @task_base + INTERVAL  6 MINUTE, @task_base + INTERVAL  6 MINUTE),
  ( 7, 1, '시연 영상 촬영',             NULL, @today + INTERVAL 14 DAY,  'TODO',        TRUE,  4, @task_base + INTERVAL  7 MINUTE, @task_base + INTERVAL  7 MINUTE),
  ( 8, 1, '최종 보고서 표지 디자인',    NULL, NULL,                      'TODO',        TRUE,  5, @task_base + INTERVAL  8 MINUTE, @task_base + INTERVAL  8 MINUTE),
  -- ④ 다른 사람 업무
  ( 9, 1, '회의록 정리',                NULL, @today - INTERVAL  1 DAY,  'IN_PROGRESS', FALSE, 1, @task_base + INTERVAL  9 MINUTE, @task_base + INTERVAL  9 MINUTE),
  (10, 1, '인터뷰 대상 섭외',           NULL, @today + INTERVAL  1 DAY,  'IN_PROGRESS', FALSE, 1, @task_base + INTERVAL 10 MINUTE, @task_base + INTERVAL 10 MINUTE),
  (11, 1, '경쟁 서비스 비교표',         NULL, @today + INTERVAL  3 DAY,  'TODO',        FALSE, 1, @task_base + INTERVAL 11 MINUTE, @task_base + INTERVAL 11 MINUTE),
  (12, 1, '데이터 분석',                NULL, @today + INTERVAL  9 DAY,  'TODO',        FALSE, 1, @task_base + INTERVAL 12 MINUTE, @task_base + INTERVAL 12 MINUTE),
  (13, 1, '프로토타입 제작',            NULL, @today - INTERVAL  2 DAY,  'DONE',        FALSE, 1, @task_base + INTERVAL 13 MINUTE, @task_base + INTERVAL 13 MINUTE),
  -- 탈퇴한 한지우가 완료한 업무: 완료한 배정은 그대로 남고 "(탈퇴한 팀원)"으로 보입니다
  (14, 1, '요구사항 정의서',            NULL, @today - INTERVAL  5 DAY,  'DONE',        FALSE, 1, @task_base + INTERVAL 14 MINUTE, @task_base + INTERVAL 14 MINUTE),
  -- 팀 2의 업무: 팀 1 사람이 열면 404
  (15, 2, '다른 팀의 업무',             NULL, @today + INTERVAL  3 DAY,  'TODO',        TRUE,  7, @task_base + INTERVAL 15 MINUTE, @task_base + INTERVAL 15 MINUTE);

-- ---------------------------------------------------------------
-- 담당자와 담당자별 상태 (task_assignment)
-- 배정 시각 = 업무 등록 + 1시간, 상태를 바꾼 시각 = 배정 + 1일
-- ---------------------------------------------------------------
INSERT INTO task_assignment (id, task_id, user_id, status, source, assigned_at, status_changed_at) VALUES
  ( 1,  1, 2, 'IN_PROGRESS', 'APPROVED', @task_base + INTERVAL  1 MINUTE + INTERVAL 1 HOUR, @task_base + INTERVAL  1 MINUTE + INTERVAL 1 HOUR + INTERVAL 1 DAY),
  ( 2,  2, 2, 'IN_PROGRESS', 'APPROVED', @task_base + INTERVAL  2 MINUTE + INTERVAL 1 HOUR, @task_base + INTERVAL  2 MINUTE + INTERVAL 1 HOUR + INTERVAL 1 DAY),
  ( 3,  2, 3, 'TODO',        'APPROVED', @task_base + INTERVAL  2 MINUTE + INTERVAL 1 HOUR, NULL),
  -- 자동 배정: 홈에 "자동 배정됨" 표시
  ( 4,  3, 2, 'TODO',        'AUTO',     @task_base + INTERVAL  3 MINUTE + INTERVAL 1 HOUR, NULL),
  ( 5,  4, 2, 'DONE',        'APPROVED', @task_base + INTERVAL  4 MINUTE + INTERVAL 1 HOUR, @task_base + INTERVAL  4 MINUTE + INTERVAL 1 HOUR + INTERVAL 1 DAY),
  ( 6,  9, 5, 'IN_PROGRESS', 'APPROVED', @task_base + INTERVAL  9 MINUTE + INTERVAL 1 HOUR, @task_base + INTERVAL  9 MINUTE + INTERVAL 1 HOUR + INTERVAL 1 DAY),
  ( 7, 10, 4, 'IN_PROGRESS', 'APPROVED', @task_base + INTERVAL 10 MINUTE + INTERVAL 1 HOUR, @task_base + INTERVAL 10 MINUTE + INTERVAL 1 HOUR + INTERVAL 1 DAY),
  ( 8, 11, 3, 'TODO',        'APPROVED', @task_base + INTERVAL 11 MINUTE + INTERVAL 1 HOUR, NULL),
  ( 9, 12, 3, 'TODO',        'APPROVED', @task_base + INTERVAL 12 MINUTE + INTERVAL 1 HOUR, NULL),
  (10, 12, 5, 'TODO',        'APPROVED', @task_base + INTERVAL 12 MINUTE + INTERVAL 1 HOUR, NULL),
  -- 팀장의 자기 지정
  (11, 13, 1, 'DONE',        'SELF',     @task_base + INTERVAL 13 MINUTE + INTERVAL 1 HOUR, @task_base + INTERVAL 13 MINUTE + INTERVAL 1 HOUR + INTERVAL 1 DAY),
  (12, 14, 6, 'DONE',        'APPROVED', @task_base + INTERVAL 14 MINUTE + INTERVAL 1 HOUR, @task_base + INTERVAL 14 MINUTE + INTERVAL 1 HOUR + INTERVAL 1 DAY);

-- ---------------------------------------------------------------
-- 담당 요청 (assign_request) — 요청함·[요청 취소]·거절 사유 확인용 (erd 4장, 프로토타입 C1·C4)
-- ---------------------------------------------------------------
INSERT INTO assign_request (id, task_id, requester_id, status, requested_at, expires_at, reject_reason, handled_by, handled_at) VALUES
  -- 참고 문헌 정리: 박하은·이서준이 요청 중(팀장 요청함에 2건, 남은 시간 약 4시간·11시간)
  (1, 6, 3, 'PENDING',  @now - INTERVAL 8 HOUR, @now + INTERVAL 4 HOUR,  NULL, NULL, NULL),
  (2, 6, 2, 'PENDING',  @now - INTERVAL 1 HOUR, @now + INTERVAL 11 HOUR, NULL, NULL, NULL),
  -- 시연 영상 촬영: 이서준의 요청이 거절됨(홈에 "거절됨 · 사유", 다시 요청할 수 있음)
  (3, 7, 2, 'REJECTED', @now - INTERVAL 2 DAY,  @now - INTERVAL 2 DAY + INTERVAL 12 HOUR,
     '촬영은 장비가 있는 도윤 님이 맡기로 했어요', 1, @now - INTERVAL 2 DAY + INTERVAL 1 HOUR);

-- ---------------------------------------------------------------
-- 배정 제안 (assign_offer) — 받은 배정 제안·배너 확인용
-- ---------------------------------------------------------------
INSERT INTO assign_offer (id, task_id, user_id, offered_by, status, expires_at, responded_at, created_at) VALUES
  -- 중간 발표 리허설 일정 잡기: 팀장 김민지 → 이서준(남은 시간 약 21시간)
  (1, 5, 2, 1, 'PENDING', @now + INTERVAL 21 HOUR, NULL, @now - INTERVAL 3 HOUR);

-- ---------------------------------------------------------------
-- 활동 기록 (activity_log) — 업무 등록 기록(TASK_CREATED)
-- 담당 요청·승인·거절·자기 지정은 기록하지 않습니다(F7-3, Q13).
-- ---------------------------------------------------------------
INSERT INTO activity_log (id, team_id, category, event_type, actor_user_id, task_id, task_title, created_at) VALUES
  ( 1, 1, 'TASK', 'TASK_CREATED', 1,  1, '인터뷰 질문지 작성',         @task_base + INTERVAL  1 MINUTE),
  ( 2, 1, 'TASK', 'TASK_CREATED', 1,  2, '자료 조사 보고서',           @task_base + INTERVAL  2 MINUTE),
  ( 3, 1, 'TASK', 'TASK_CREATED', 1,  3, '설문 문항 정리',             @task_base + INTERVAL  3 MINUTE),
  ( 4, 1, 'TASK', 'TASK_CREATED', 1,  4, '발표 자료 목차',             @task_base + INTERVAL  4 MINUTE),
  ( 5, 1, 'TASK', 'TASK_CREATED', 1,  5, '중간 발표 리허설 일정 잡기', @task_base + INTERVAL  5 MINUTE),
  ( 6, 1, 'TASK', 'TASK_CREATED', 1,  6, '참고 문헌 정리',             @task_base + INTERVAL  6 MINUTE),
  ( 7, 1, 'TASK', 'TASK_CREATED', 4,  7, '시연 영상 촬영',             @task_base + INTERVAL  7 MINUTE),
  ( 8, 1, 'TASK', 'TASK_CREATED', 5,  8, '최종 보고서 표지 디자인',    @task_base + INTERVAL  8 MINUTE),
  ( 9, 1, 'TASK', 'TASK_CREATED', 1,  9, '회의록 정리',                @task_base + INTERVAL  9 MINUTE),
  (10, 1, 'TASK', 'TASK_CREATED', 1, 10, '인터뷰 대상 섭외',           @task_base + INTERVAL 10 MINUTE),
  (11, 1, 'TASK', 'TASK_CREATED', 1, 11, '경쟁 서비스 비교표',         @task_base + INTERVAL 11 MINUTE),
  (12, 1, 'TASK', 'TASK_CREATED', 1, 12, '데이터 분석',                @task_base + INTERVAL 12 MINUTE),
  (13, 1, 'TASK', 'TASK_CREATED', 1, 13, '프로토타입 제작',            @task_base + INTERVAL 13 MINUTE),
  (14, 1, 'TASK', 'TASK_CREATED', 1, 14, '요구사항 정의서',            @task_base + INTERVAL 14 MINUTE),
  (15, 2, 'TASK', 'TASK_CREATED', 7, 15, '다른 팀의 업무',             @task_base + INTERVAL 15 MINUTE);

COMMIT;
