-- 팀플랜 테이블 (docs/erd.md 2장 기준)
-- 지금 백엔드가 쓰는 8개 테이블만 만듭니다: users, team, team_member, task, task_assignment,
--   assign_offer, assign_request, activity_log
-- 토큰·초대(인증 단계), 팀 운영·투표(L8~L10) 테이블은 해당 단계에서 추가합니다.
-- Refresh 토큰 테이블(refresh_token)은 06_create_refresh_token.sql에 있습니다. 이 파일 다음에 실행합니다.
--
-- 같은 이름의 테이블이 이미 있으면 CREATE TABLE이 오류로 멈춥니다(기존 테이블과 데이터는 그대로).
-- 삭제(DROP) 문은 넣지 않았습니다.
--
-- 공통 규칙 (erd 0-2)
-- - PK는 BIGINT AUTO_INCREMENT, 상태 값은 VARCHAR(20) 영문 대문자 코드
-- - 시각은 DATETIME(KST), 마감일은 DATE
-- - FK 삭제 동작은 모두 RESTRICT
-- - "대기 중인 것은 1개만" 같은 조건부 UNIQUE는 생성 열 active_flag로 만듭니다
--
-- 실행할 DB는 명령에서 고릅니다. 개발용 teamplan_dev와 테스트용 teamplan_test에 같은 파일을 씁니다.
--   mysql -u root -p --default-character-set=utf8mb4 teamplan_dev  < 02_create_tables.sql
--   mysql -u root -p --default-character-set=utf8mb4 teamplan_test < 02_create_tables.sql

-- A1. 회원 계정
CREATE TABLE users (
  id                 BIGINT       NOT NULL AUTO_INCREMENT,
  email              VARCHAR(255) NOT NULL,
  password_hash      VARCHAR(100) NOT NULL,
  display_name       VARCHAR(20)  NOT NULL,
  email_verified_at  DATETIME     NULL,
  failed_login_count INT          NOT NULL DEFAULT 0,
  locked_until       DATETIME     NULL,
  last_team_id       BIGINT       NULL,
  created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_users_email (email)
) ENGINE=InnoDB;

-- B1. 팀. 팀장은 leader_user_id로만 판단합니다
CREATE TABLE team (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  name           VARCHAR(30) NOT NULL,
  capacity       TINYINT     NOT NULL DEFAULT 6,
  leader_user_id BIGINT      NULL,
  created_by     BIGINT      NOT NULL,
  deleted_at     DATETIME    NULL,
  created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  version        INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT ck_team_capacity CHECK (capacity BETWEEN 2 AND 10),
  CONSTRAINT fk_team_leader     FOREIGN KEY (leader_user_id) REFERENCES users (id),
  CONSTRAINT fk_team_created_by FOREIGN KEY (created_by)     REFERENCES users (id)
) ENGINE=InnoDB;

-- users.last_team_id → team.id (두 테이블이 서로 가리켜서 team을 만든 뒤에 붙입니다)
ALTER TABLE users
  ADD CONSTRAINT fk_users_last_team FOREIGN KEY (last_team_id) REFERENCES team (id);

-- B3. 팀 참여. 팀·사람당 한 행
CREATE TABLE team_member (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  team_id        BIGINT      NOT NULL,
  user_id        BIGINT      NOT NULL,
  status         VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE / LEFT / KICKED / EXPELLED
  joined_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  left_at        DATETIME    NULL,
  rejoin_blocked BOOLEAN     NOT NULL DEFAULT FALSE,
  PRIMARY KEY (id),
  UNIQUE KEY uk_team_member (team_id, user_id),
  CONSTRAINT fk_team_member_team FOREIGN KEY (team_id) REFERENCES team (id),
  CONSTRAINT fk_team_member_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

-- C1. 업무. status·unassigned는 담당 배정이 바뀔 때 TaskStatusCalculator가 다시 계산해 저장합니다
CREATE TABLE task (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  team_id     BIGINT        NOT NULL,
  title       VARCHAR(100)  NOT NULL,
  description VARCHAR(2000) NULL,
  due_date    DATE          NULL,
  status      VARCHAR(20)   NOT NULL DEFAULT 'TODO',  -- TODO / IN_PROGRESS / DONE
  unassigned  BOOLEAN       NOT NULL DEFAULT TRUE,
  created_by  BIGINT        NOT NULL,
  deleted_at  DATETIME      NULL,
  created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  version     INT           NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_task_list (team_id, deleted_at, unassigned, due_date),
  CONSTRAINT fk_task_team       FOREIGN KEY (team_id)    REFERENCES team (id),
  CONSTRAINT fk_task_created_by FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE=InnoDB;

-- C2. 담당자와 담당자별 상태. 끝나도 지우지 않고 ended_at·end_reason을 채웁니다
CREATE TABLE task_assignment (
  id                BIGINT      NOT NULL AUTO_INCREMENT,
  task_id           BIGINT      NOT NULL,
  user_id           BIGINT      NOT NULL,
  status            VARCHAR(20) NOT NULL DEFAULT 'TODO',  -- TODO / IN_PROGRESS / DONE
  source            VARCHAR(20) NOT NULL,                 -- APPROVED / OFFER / SELF / AUTO / VOTE
  assigned_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  status_changed_at DATETIME    NULL,
  ended_at          DATETIME    NULL,
  end_reason        VARCHAR(20) NULL,                     -- REMOVED / REFUSED / MEMBER_LEFT
  active_flag       TINYINT AS (IF(ended_at IS NULL, 1, NULL)) STORED,
  version           INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_task_assignment_active (task_id, user_id, active_flag),
  CONSTRAINT ck_task_assignment_end CHECK (
    (ended_at IS NULL AND end_reason IS NULL) OR (ended_at IS NOT NULL AND end_reason IS NOT NULL)),
  CONSTRAINT fk_task_assignment_task FOREIGN KEY (task_id) REFERENCES task (id),
  CONSTRAINT fk_task_assignment_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

-- C3. 팀장의 배정 제안 (24시간 응답 기한)
CREATE TABLE assign_offer (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  task_id      BIGINT      NOT NULL,
  user_id      BIGINT      NOT NULL,
  offered_by   BIGINT      NOT NULL,
  status       VARCHAR(20) NOT NULL DEFAULT 'PENDING',  -- PENDING / ACCEPTED / REJECTED / EXPIRED / CANCELLED
  expires_at   DATETIME    NOT NULL,
  responded_at DATETIME    NULL,
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  active_flag  TINYINT AS (IF(status = 'PENDING', 1, NULL)) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uk_assign_offer_pending (task_id, user_id, active_flag),
  CONSTRAINT fk_assign_offer_task       FOREIGN KEY (task_id)    REFERENCES task (id),
  CONSTRAINT fk_assign_offer_user       FOREIGN KEY (user_id)    REFERENCES users (id),
  CONSTRAINT fk_assign_offer_offered_by FOREIGN KEY (offered_by) REFERENCES users (id)
) ENGINE=InnoDB;

-- C4. 담당 요청 (12시간 처리 기한)
CREATE TABLE assign_request (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  task_id       BIGINT       NOT NULL,
  requester_id  BIGINT       NOT NULL,
  status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING',  -- PENDING / APPROVED / REJECTED / CANCELLED / ESCALATED
  requested_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at    DATETIME     NOT NULL,
  reject_reason VARCHAR(200) NULL,
  handled_by    BIGINT       NULL,
  handled_at    DATETIME     NULL,
  active_flag   TINYINT AS (IF(status = 'PENDING', 1, NULL)) STORED,
  version       INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_assign_request_pending (task_id, requester_id, active_flag),
  CONSTRAINT fk_assign_request_task       FOREIGN KEY (task_id)      REFERENCES task (id),
  CONSTRAINT fk_assign_request_requester  FOREIGN KEY (requester_id) REFERENCES users (id),
  CONSTRAINT fk_assign_request_handled_by FOREIGN KEY (handled_by)   REFERENCES users (id)
) ENGINE=InnoDB;

-- E1. 활동 기록. 추가만 하고 고치거나 지우지 않습니다
-- vote_id의 FK(→ vote.id)는 vote 테이블을 만드는 투표 단계(L8)에서 붙입니다.
CREATE TABLE activity_log (
  id                   BIGINT       NOT NULL AUTO_INCREMENT,
  team_id              BIGINT       NOT NULL,
  category             VARCHAR(20)  NOT NULL,  -- TASK / TEAM
  event_type           VARCHAR(30)  NOT NULL,  -- TASK_CREATED / STATUS_CHANGED / ...
  actor_user_id        BIGINT       NULL,
  on_behalf_of_user_id BIGINT       NULL,
  task_id              BIGINT       NULL,
  task_title           VARCHAR(100) NULL,
  target_user_id       BIGINT       NULL,
  vote_id              BIGINT       NULL,
  detail               JSON         NULL,
  created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_activity_log_team_time (team_id, created_at),
  CONSTRAINT fk_activity_log_team         FOREIGN KEY (team_id)              REFERENCES team (id),
  CONSTRAINT fk_activity_log_actor        FOREIGN KEY (actor_user_id)        REFERENCES users (id),
  CONSTRAINT fk_activity_log_on_behalf_of FOREIGN KEY (on_behalf_of_user_id) REFERENCES users (id),
  CONSTRAINT fk_activity_log_task         FOREIGN KEY (task_id)              REFERENCES task (id),
  CONSTRAINT fk_activity_log_target       FOREIGN KEY (target_user_id)       REFERENCES users (id)
) ENGINE=InnoDB;
