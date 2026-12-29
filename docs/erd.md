# 팀플랜 v1 데이터베이스 설계 (ERD)

> MySQL에 실제로 저장할 테이블 설계입니다. 기능 규칙과 정책은 `docs/features.md`, 화면은 `docs/ui-spec.md`, 구조는 `docs/architecture.md`를 따릅니다.
> 이 문서의 설계 결정은 모두 사용자가 2026-12-23에 정했습니다(0-1). 아직 DB와 Java 코드는 만들지 않았습니다.
> `docs/policies.md`는 적용하지 않습니다(사용자 결정 2026-12-22). 그래서 업무 취소 상태, 업무 규모, 담당자 1명 제한, 팀 최종 마감일은 테이블에 없습니다.

---

## 0. 설계 기준

### 0-1. 설계 결정 (사용자 결정 2026-12-23)

| 구분 | 결정 | 이유 |
|---|---|---|
| 삭제 방식 | 업무와 팀은 `deleted_at`으로 표시만 합니다(소프트 삭제). 팀은 30일 뒤 예약 작업이 실제로 지웁니다 | 업무를 지워도 활동 기록과 기여도가 유지되고(0-3, F6-3), 팀은 30일 보관합니다(0-3) |
| 업무 전체 상태 | `task.status`와 `task.unassigned`를 저장하고, 담당 배정이 바뀔 때마다 다시 계산해 저장합니다 | 홈·대시보드·칸반 조회와 집계를 단순하게 합니다. 계산은 `TaskStatusCalculator` 한 곳에서만 합니다 |
| 팀 참여 기록 | 팀·사람당 한 행(UNIQUE). 다시 참여하면 같은 행을 갱신합니다 | 중복 참여를 DB가 막습니다. 참여·탈퇴 이력은 활동 기록(F18)에 남습니다 |
| 요청 테이블 | 종류별로 나눕니다: 담당 요청 / 팀 삭제·팀원 내보내기 요청 / 팀장 내보내기 요청 | 종류마다 필수 열과 상태 흐름이 다릅니다. 요청함(C4)은 Service에서 합쳐 보여 줍니다 |
| 투표 대상 | `vote`에 대상별 FK 열 3개를 두고, CHECK로 정확히 하나만 채우게 합니다 | 투표 엔진(F13)은 하나로 두면서 FK로 정확성을 지킵니다 |
| 로그인 | JWT. Refresh 토큰(14일)을 해시로 DB에 저장합니다 | architecture.md 9장 T1·T2 |
| 시각 | `DATETIME`을 KST(Asia/Seoul)로 저장합니다 | architecture.md 9장 T9 |
| 테이블 생성 | `backend/db`의 SQL 파일로 만들고, JPA는 `ddl-auto=validate`로 검사만 합니다 (사용자 결정 2026-12-28. 처음 결정은 `ddl-auto=update`) | architecture.md 9장 T8 |
| 입력 길이 (새 정책) | 팀 이름 30자, 업무·과제 제목 100자, 설명 2,000자, 거절 사유 200자. 앞뒤 공백을 지우고, 공백만 있으면 빈 값으로 봅니다 | features.md 0-5에 반영 |
| 초대 유효기간 변경 (새 정책) | 바꾼 시점부터 새로 계산합니다. 링크와 코드는 그대로 둡니다 | features.md F4-3에 반영 |

### 0-2. 공통 규칙
- **DB 환경**: MySQL 8.0.16 이상(CHECK 제약을 쓰기 때문), InnoDB, 문자셋 `utf8mb4`
- **이름 규칙**
  - 테이블과 열 이름은 snake_case, 테이블 이름은 단수형으로 씁니다.
  - 예외: 회원 테이블은 `users`입니다. `USER`가 MySQL 키워드라서 도구에 따라 충돌하기 때문입니다.
- **PK**: 모두 `id BIGINT AUTO_INCREMENT`입니다. 예외는 `vote_voter`로, 복합 PK를 씁니다.
- **상태 값**: `VARCHAR(20)`에 영문 대문자 코드로 저장합니다(JPA `@Enumerated(EnumType.STRING)`). MySQL ENUM 타입은 값을 추가할 때마다 테이블을 바꿔야 해서 쓰지 않습니다.
- **시각과 날짜**
  - 시각은 `DATETIME`(KST, 초 단위), 마감일은 `DATE`(날짜만)입니다.
  - 마감일 판정(임박 D-0~D-3, 마감일 23:59까지)은 서버의 `KstClock`에서만 합니다(features 0-2).
- **공통 열**: `created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP`. 행이 수정되는 테이블에만 `updated_at`을 둡니다.
- **낙관적 잠금**
  - 대상: 여러 사람이나 예약 작업이 동시에 바꿀 수 있는 테이블(`team`, `task`, `task_assignment`, `assign_request`, `vote`)
  - 방법: `version INT NOT NULL DEFAULT 0`을 두고 JPA `@Version`을 씁니다.
  - 충돌하면 409로 응답하고, 화면은 E6를 보여 줍니다.
- **조건부 UNIQUE** (예: "대기 중인 요청은 1개만")
  - MySQL은 조건을 건 UNIQUE를 지원하지 않아서 **생성 열**을 씁니다.
    ```sql
    active_flag TINYINT AS (IF(status = 'PENDING', 1, NULL)) STORED,
    UNIQUE KEY uk_... (task_id, requester_id, active_flag)
    ```
  - 조건에 맞지 않는 행은 `active_flag`가 NULL이 되어 여러 행이 허용됩니다.
  - JPA에서는 `@Column(insertable=false, updatable=false, columnDefinition="TINYINT AS (...) STORED")`로 지정합니다.
- **CHECK**: Hibernate `@Check`로 지정합니다. ddl-auto로 만들기 어려운 제약은 Service에서도 똑같이 검사합니다.
- **FK 삭제 동작**
  - 모두 RESTRICT입니다(CASCADE를 쓰지 않음).
  - 회원은 v1에서 지우지 않습니다.
  - 팀은 30일 정리 작업이 자식 테이블부터 순서대로 지웁니다.
- **실제로 행을 지우는 경우**는 셋뿐입니다.
  - 30일이 지난 팀과 그 데이터
  - 만료된 토큰
  - 인증을 마친 뒤의 `pending_invite`
  - 그 밖의 데이터는 상태와 시각 열로 표시만 합니다.

---

## 1. 테이블 관계와 ERD

그림은 2장 표와 하나씩 맞춰 그렸습니다.
- 선 이름은 FK 열 이름입니다. 표의 FK 열마다 선이 하나 있습니다.
- 자료형은 길이 없이 씁니다(길이는 2장 표에 있음).
- `PK`·`FK`·`UK`는 키, 따옴표 안은 설명입니다.
- 조건부 UNIQUE에 쓰는 생성 열(`active_flag`, `target_key`)은 설명에 `생성 열, UNIQUE(...)`로 적었습니다(0-2).
- 다른 영역의 테이블은 이름과 PK만 다시 보여 줍니다.

선 읽는 법

| 기호 | 뜻 |
|---|---|
| `\|\|--o{` | 부모 1개(반드시 있음) : 자식 0개 이상 — FK가 NOT NULL |
| `\|o--o{` | 부모 0~1개 : 자식 0개 이상 — FK가 NULL일 수 있음 |
| `\|\|--o\|` | 부모 1개 : 자식 0~1개 — 일대일 |

### 1-1. 전체 요약

```mermaid
erDiagram
    users ||--o{ team_member : "참여"
    team  ||--o{ team_member : "팀원"
    users |o--o{ team : "팀장"
    team  ||--o{ invite : "초대"
    users ||--o{ refresh_token : "로그인 유지"
    users ||--o| pending_invite : "기억해 둔 초대"
    team  ||--o{ task : "업무"
    task  ||--o{ task_assignment : "담당"
    users ||--o{ task_assignment : "담당"
    task  ||--o{ assign_offer : "배정 제안"
    task  ||--o{ assign_request : "담당 요청"
    team  ||--o{ team_request : "삭제·내보내기 요청"
    team  ||--o{ leader_kick_request : "팀장 내보내기"
    team  ||--o{ leader_election : "팀장 교체"
    leader_election ||--o{ election_candidate : "지원"
    leader_election ||--o{ election_nomination : "지명"
    team  ||--o{ leader_absence : "잠수"
    team_request    |o--o{ vote : "투표 대상"
    assign_request  |o--o{ vote : "투표 대상"
    leader_election |o--o{ vote : "투표 대상"
    vote  ||--o{ vote_voter : "투표권자"
    users ||--o{ vote_voter : "투표권"
    vote_voter ||--o| ballot : "표"
    team  ||--o{ activity_log : "기록"
```

토큰 테이블 3개(`refresh_token`, `email_verification_token`, `password_reset_token`)는 모두 `users`에 같은 방식으로 붙습니다. 요약에는 `refresh_token`만 그렸습니다.

### 1-2. 계정·팀 (A, B)

```mermaid
erDiagram
    users {
        bigint id PK
        varchar email UK "소문자, 앞뒤 공백 제거"
        varchar password_hash "BCrypt"
        varchar display_name "2~20자"
        datetime email_verified_at "NULL=미인증"
        int failed_login_count
        datetime locked_until
        bigint last_team_id FK "마지막에 본 팀"
    }
    refresh_token {
        bigint id PK
        bigint user_id FK
        char token_hash UK "SHA-256"
        datetime expires_at "+14일"
        datetime revoked_at
    }
    email_verification_token {
        bigint id PK
        bigint user_id FK
        char token_hash UK
        datetime expires_at "+24시간"
        datetime used_at
    }
    password_reset_token {
        bigint id PK
        bigint user_id FK
        char token_hash UK
        datetime expires_at "+1시간"
        datetime used_at
    }
    pending_invite {
        bigint id PK
        bigint user_id FK, UK "한 사람당 1개"
        bigint invite_id FK
    }
    team {
        bigint id PK
        varchar name "1~30자"
        tinyint capacity "CHECK 2~10"
        bigint leader_user_id FK "NULL=팀장 교체 중"
        bigint created_by FK
        datetime deleted_at "소프트 삭제"
        int version
    }
    invite {
        bigint id PK
        bigint team_id FK
        char link_token UK
        varchar code UK
        varchar validity "DAYS_1/DAYS_7/UNLIMITED"
        datetime expires_at "UNLIMITED면 NULL"
        datetime revoked_at
        tinyint active_flag "생성 열, UNIQUE(team_id, active_flag)"
    }
    team_member {
        bigint id PK
        bigint team_id FK "UNIQUE(team_id, user_id)"
        bigint user_id FK
        varchar status "ACTIVE/LEFT/KICKED/EXPELLED"
        datetime joined_at
        datetime left_at
        boolean rejoin_blocked
    }
    users  ||--o{ refresh_token : "user_id"
    users  ||--o{ email_verification_token : "user_id"
    users  ||--o{ password_reset_token : "user_id"
    users  ||--o| pending_invite : "user_id"
    invite ||--o{ pending_invite : "invite_id"
    team   |o--o{ users : "last_team_id"
    users  |o--o{ team : "leader_user_id"
    users  ||--o{ team : "created_by"
    team   ||--o{ invite : "team_id"
    team   ||--o{ team_member : "team_id"
    users  ||--o{ team_member : "user_id"
```

### 1-3. 업무 (C)

```mermaid
erDiagram
    users {
        bigint id PK
    }
    team {
        bigint id PK
    }
    task {
        bigint id PK
        bigint team_id FK
        varchar title "1~100자"
        varchar description "2,000자까지"
        date due_date
        varchar status "TODO/IN_PROGRESS/DONE, 계산해 저장"
        boolean unassigned "TRUE=임시 목록"
        bigint created_by FK
        datetime deleted_at "소프트 삭제"
        int version
    }
    task_assignment {
        bigint id PK
        bigint task_id FK
        bigint user_id FK
        varchar status "담당자별 TODO/IN_PROGRESS/DONE"
        varchar source "APPROVED/OFFER/SELF/AUTO/VOTE"
        datetime assigned_at
        datetime ended_at "NULL=담당 중"
        varchar end_reason "REMOVED/REFUSED/MEMBER_LEFT"
        tinyint active_flag "생성 열, UNIQUE(task_id, user_id, active_flag)"
        int version
    }
    assign_offer {
        bigint id PK
        bigint task_id FK
        bigint user_id FK "제안받은 사람"
        bigint offered_by FK
        varchar status "PENDING/ACCEPTED/REJECTED/EXPIRED/CANCELLED"
        datetime expires_at "+24시간"
        tinyint active_flag "생성 열, UNIQUE(task_id, user_id, active_flag)"
    }
    assign_request {
        bigint id PK
        bigint task_id FK
        bigint requester_id FK
        varchar status "PENDING/APPROVED/REJECTED/CANCELLED/ESCALATED"
        datetime requested_at
        datetime expires_at "+12시간"
        varchar reject_reason "200자까지"
        bigint handled_by FK
        tinyint active_flag "생성 열, UNIQUE(task_id, requester_id, active_flag)"
        int version
    }
    team  ||--o{ task : "team_id"
    users ||--o{ task : "created_by"
    task  ||--o{ task_assignment : "task_id"
    users ||--o{ task_assignment : "user_id"
    task  ||--o{ assign_offer : "task_id"
    users ||--o{ assign_offer : "user_id"
    users ||--o{ assign_offer : "offered_by"
    task  ||--o{ assign_request : "task_id"
    users ||--o{ assign_request : "requester_id"
    users |o--o{ assign_request : "handled_by"
```

### 1-4. 팀 운영·투표 (D)

```mermaid
erDiagram
    users {
        bigint id PK
    }
    team {
        bigint id PK
    }
    assign_request {
        bigint id PK
    }
    team_request {
        bigint id PK
        bigint team_id FK
        varchar type "DELETE_TEAM/KICK_MEMBER"
        bigint target_user_id FK "CHECK: KICK_MEMBER만 필수"
        bigint requester_id FK
        varchar status "WAITING/VOTING/CANCELLED/CLOSED"
        datetime expires_at "WAITING이면 +12시간"
        datetime accepted_at
        bigint accepted_by FK "NULL=자동 접수"
        bigint target_key "생성 열, UNIQUE(team_id, type, target_key)"
    }
    leader_kick_request {
        bigint id PK
        bigint team_id FK
        bigint leader_user_id FK
        bigint requester_id FK
        varchar status "ACTIVE/CANCELLED/EXPIRED/EXECUTED"
        datetime requested_at
        tinyint active_flag "생성 열, UNIQUE(team_id, leader_user_id, requester_id, active_flag)"
    }
    vote {
        bigint id PK
        bigint team_id FK
        varchar purpose "DELETE_TEAM/KICK_MEMBER/ASSIGN_REQUEST/LEADER_ELECTION"
        varchar kind "YES_NO/CANDIDATE"
        bigint team_request_id FK "대상 FK 셋 중 하나만(CHECK)"
        bigint assign_request_id FK
        bigint election_id FK
        tinyint round "1=본투표, 2=재투표"
        bigint parent_vote_id FK
        varchar stage "OPEN/RECONFIRM/DECIDING/CLOSED"
        datetime deadline
        varchar result "PASSED/REJECTED/NO_RESPONSE/ELECTED"
        int yes_count
        int no_count
        bigint elected_user_id FK
        bigint decided_by FK
        int version
    }
    vote_voter {
        bigint vote_id PK, FK
        bigint user_id PK, FK
        datetime removed_at "투표 중 탈퇴"
    }
    ballot {
        bigint id PK
        bigint vote_id FK "UNIQUE(vote_id, user_id)"
        bigint user_id FK "(vote_id, user_id) → vote_voter"
        varchar choice "YES/NO, CHECK 둘 중 하나"
        bigint candidate_user_id FK
        datetime voted_at
        datetime changed_at
        datetime invalidated_at
    }
    leader_election {
        bigint id PK
        bigint team_id FK
        varchar trigger_type "LEADER_REQUEST/ABSENCE/LEADER_KICKED"
        bigint previous_leader_id FK
        tinyint vote_hours "CHECK 1~24"
        varchar status "APPLYING/NOMINATING/VOTING/DONE/CANCELLED"
        datetime apply_deadline
        bigint new_leader_id FK
        tinyint active_flag "생성 열, UNIQUE(team_id, active_flag)"
    }
    election_candidate {
        bigint id PK
        bigint election_id FK "UNIQUE(election_id, user_id)"
        bigint user_id FK
        datetime applied_at "먼저 지원한 순서"
    }
    election_nomination {
        bigint id PK
        bigint election_id FK
        bigint nominee_id FK
        varchar status "PENDING/ACCEPTED/REJECTED"
        datetime expires_at "+12시간"
        tinyint active_flag "생성 열, UNIQUE(election_id, active_flag)"
    }
    leader_absence {
        bigint id PK
        bigint team_id FK
        bigint leader_user_id FK
        datetime started_at
        datetime ended_at
        tinyint active_flag "생성 열, UNIQUE(team_id, leader_user_id, active_flag)"
    }
    team  ||--o{ team_request : "team_id"
    users |o--o{ team_request : "target_user_id"
    users ||--o{ team_request : "requester_id"
    users |o--o{ team_request : "accepted_by"
    team  ||--o{ leader_kick_request : "team_id"
    users ||--o{ leader_kick_request : "leader_user_id"
    users ||--o{ leader_kick_request : "requester_id"
    team  ||--o{ vote : "team_id"
    team_request    |o--o{ vote : "team_request_id"
    assign_request  |o--o{ vote : "assign_request_id"
    leader_election |o--o{ vote : "election_id"
    vote  |o--o{ vote : "parent_vote_id"
    users |o--o{ vote : "elected_user_id"
    users |o--o{ vote : "decided_by"
    vote  ||--o{ vote_voter : "vote_id"
    users ||--o{ vote_voter : "user_id"
    vote_voter ||--o| ballot : "(vote_id, user_id)"
    users |o--o{ ballot : "candidate_user_id"
    team  ||--o{ leader_election : "team_id"
    users |o--o{ leader_election : "previous_leader_id"
    users |o--o{ leader_election : "new_leader_id"
    leader_election ||--o{ election_candidate : "election_id"
    users ||--o{ election_candidate : "user_id"
    leader_election ||--o{ election_nomination : "election_id"
    users ||--o{ election_nomination : "nominee_id"
    team  ||--o{ leader_absence : "team_id"
    users ||--o{ leader_absence : "leader_user_id"
```

### 1-5. 기록 (E)

```mermaid
erDiagram
    users {
        bigint id PK
    }
    team {
        bigint id PK
    }
    task {
        bigint id PK
    }
    vote {
        bigint id PK
    }
    activity_log {
        bigint id PK
        bigint team_id FK
        varchar category "TASK/TEAM"
        varchar event_type
        bigint actor_user_id FK "NULL=예약 작업"
        bigint on_behalf_of_user_id FK "팀장이 대신 바꾼 경우"
        bigint task_id FK
        varchar task_title "기록할 때의 제목 사본"
        bigint target_user_id FK
        bigint vote_id FK
        json detail
        datetime created_at
    }
    team  ||--o{ activity_log : "team_id"
    users |o--o{ activity_log : "actor_user_id"
    users |o--o{ activity_log : "on_behalf_of_user_id"
    task  |o--o{ activity_log : "task_id"
    users |o--o{ activity_log : "target_user_id"
    vote  |o--o{ activity_log : "vote_id"
```

### 1-6. 관계의 종류

| 관계 | 종류 | 구현 | 설명 |
|---|---|---|---|
| users ↔ team (참여) | **다대다** | 중간 테이블 `team_member` | 한 사람이 여러 팀에, 한 팀에 여러 사람이 참여합니다 |
| task ↔ users (담당) | **다대다** | 중간 테이블 `task_assignment` | 공동 담당(인원 제한 없음), 한 사람이 여러 업무를 맡습니다 |
| task ↔ users (배정 제안, 담당 요청) | **다대다** | `assign_offer`, `assign_request` | 같은 업무에 여러 사람이, 한 사람이 여러 업무에 제안을 받거나 요청합니다. 행마다 상태와 기한이 있습니다 |
| vote ↔ users (투표권) | **다대다** | 중간 테이블 `vote_voter` | 한 투표에 여러 투표권자, 한 사람이 여러 투표에 참여합니다 |
| leader_election ↔ users (지원, 지명) | **다대다** | `election_candidate`, `election_nomination` | 한 교체에 여러 지원자, 한 사람이 여러 교체에 지원합니다 |
| vote_voter – ballot | **일대일**(표는 0~1장) | `ballot`의 (vote_id, user_id) FK + UNIQUE | 투표권자마다 표는 최대 1장입니다 |
| users – pending_invite | **일대일**(0~1개) | `pending_invite.user_id` UNIQUE | 사람마다 기억해 둔 초대는 최대 1개입니다 |
| users – team (팀장) | **일대다** | `team.leader_user_id` (NULL 허용) | 팀마다 팀장은 0~1명, 한 사람이 여러 팀의 팀장일 수 있습니다 |
| team – invite | **일대다** | `invite.team_id` + UNIQUE(team_id, active_flag) | 재발급 이력은 여러 행으로 남고, 쓸 수 있는 초대는 팀마다 1개입니다 |
| team – task, team – team_request·leader_kick_request·leader_election·leader_absence·activity_log | **일대다** | 자식 쪽의 `team_id` | 팀 하나에 여러 행이 붙습니다 |
| task – task_assignment·assign_offer·assign_request | **일대다** | 자식 쪽의 `task_id` | |
| users – 토큰 3개 | **일대다** | 자식 쪽의 `user_id` | 기기나 발송마다 행이 하나씩 생깁니다 |
| team_request·assign_request·leader_election – vote | **일대다** | `vote`의 대상 FK 3개 중 하나 + CHECK | 재투표는 같은 대상으로 새 행을 만들어서, 대상 하나에 투표가 1~2개 생깁니다 |
| vote – vote (재투표) | **일대다**(자기 참조) | `vote.parent_vote_id` | 재투표가 원래 투표를 가리킵니다 |
| users – "누가 했는지" 열 | **일대다** | `created_by`, `offered_by`, `handled_by`, `accepted_by`, `decided_by`, `actor_user_id` 등 | 처리한 사람을 남기는 FK입니다 |

### 1-7. 중간 테이블이 필요한 이유
1. **관계형 DB는 다대다를 열 하나로 저장하지 못합니다.**
   - 예를 들어 `team`에 "팀원 목록" 열을 둘 수 없습니다. 한 칸에 값을 여러 개 넣으면 검색, 제약, FK를 걸 수 없습니다.
   - 그래서 "누가 어느 팀에" 같은 짝을 한 행씩 저장하는 테이블을 둡니다.
2. **관계 자체에 저장할 정보가 있습니다.**
   - `team_member`: 참여 상태, 참여 시각(자동 배정의 "먼저 참여한 사람" 기준), 다시 참여할 수 있는지
   - `task_assignment`: 담당자별 진행 상태(F8), 맡게 된 방식, 담당이 끝난 시각과 이유
   - `vote_voter`: 투표를 시작할 때의 명단, 투표 중 탈퇴한 시각
   - `election_candidate`: 지원 순서(동률이면 먼저 지원한 후보)
3. **제약으로 규칙을 DB가 직접 지킵니다.**
   - UNIQUE(team_id, user_id): 같은 팀에 두 번 참여할 수 없음
   - UNIQUE(task_id, user_id, active_flag): 같은 업무를 동시에 두 번 맡을 수 없음
   - ballot → vote_voter FK: 투표권자만 투표할 수 있음
4. **기록과 기여도가 남습니다.**
   - 담당이 끝나도 행을 지우지 않고 `ended_at`만 채웁니다.
   - 그래서 완료 기록과 기여도가 유지됩니다(features 0-3).

### 1-8. 순환 참조와 DB로 막지 못하는 규칙
- **순환 참조**: `users.last_team_id → team`과 `team.leader_user_id·created_by → users`가 서로를 가리킵니다.
  - `last_team_id`가 NULL을 허용하므로 만드는 순서에는 문제가 없습니다. 회원을 먼저 만들고, 팀을 고를 때 채웁니다.
  - 30일 정리 작업은 이 팀을 가리키는 `users.last_team_id`를 먼저 NULL로 바꾼 뒤 팀을 지웁니다(B1).
- **DB 제약으로 막지 못해서 Service에서 검사하는 규칙**: 다른 테이블의 상태를 봐야 하는 규칙이라 FK나 CHECK로는 표현할 수 없습니다.
  - `team.leader_user_id`는 그 팀의 ACTIVE 팀원이어야 합니다.
  - `vote_voter.user_id`, `assign_offer.user_id`, `election_candidate.user_id`는 그 팀의 ACTIVE 팀원이어야 합니다.
  - `team_request.target_user_id`는 팀장도 요청자 본인도 아니어야 합니다(F14-2).
  - `ballot.candidate_user_id`는 그 선출의 `election_candidate`에 있어야 합니다.
  - 정원: ACTIVE 팀원 수는 `team.capacity`를 넘지 않아야 합니다(`team` 행을 잠그고 셈).
  - `task.status`·`unassigned`는 진행 중인 `task_assignment`로 계산한 값과 같아야 합니다(`TaskStatusCalculator`).

### 1-9. 영역별 테이블

| 영역 | 테이블 | 관련 기능 |
|---|---|---|
| A. 계정 | `users`, `refresh_token`, `email_verification_token`, `password_reset_token`, `pending_invite` | F1, F2 |
| B. 팀 | `team`, `invite`, `team_member` | F2~F5, F15-1 |
| C. 업무 | `task`, `task_assignment`, `assign_offer`, `assign_request` | F3, F6~F11, F15 |
| D. 팀 운영 | `team_request`, `leader_kick_request`, `vote`, `vote_voter`, `ballot`, `leader_election`, `election_candidate`, `election_nomination`, `leader_absence` | F13~F17 |
| E. 기록 | `activity_log` | F12, F18 |

---

## 2. 테이블 상세

표기: **필수** = NOT NULL, 기본값 `—` = 없음, **AUTO** = AUTO_INCREMENT, **생성 열** = STORED 생성 열(0-2)

### A. 계정

#### A1. `users` — 회원 계정 (F1, F2)
목적: 로그인하는 사람과 이메일 인증, 로그인 잠금, 마지막에 본 팀을 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| email | VARCHAR(255) | ○ | — | **UNIQUE**. 소문자로 바꾸고 앞뒤 공백을 지워 저장 |
| password_hash | VARCHAR(100) | ○ | — | BCrypt 해시. 평문 저장 금지(F1-1) |
| display_name | VARCHAR(20) | ○ | — | 2~20자(F1-1) |
| email_verified_at | DATETIME | | NULL | NULL이면 미인증(F1-3) |
| failed_login_count | INT | ○ | 0 | 연속 실패 횟수 |
| locked_until | DATETIME | | NULL | 5번 연속 실패하면 지금 + 10분(F1-2) |
| last_team_id | BIGINT | | NULL | FK → team.id. 마지막에 본 팀(F2) |
| created_at | DATETIME | ○ | 현재 | |
| updated_at | DATETIME | ○ | 현재 | |

- 등록: 가입할 때 만듭니다. 이메일이 중복되면 UNIQUE 제약으로 거부합니다.
- 수정
  - 로그인에 성공하면 `failed_login_count`를 0으로 되돌립니다.
  - 인증하면 `email_verified_at`을 채웁니다.
  - 팀을 고르면 `last_team_id`를 바꿉니다.
- 삭제: v1에는 회원 탈퇴가 없어서 지우지 않습니다.
- 조회 규칙: `last_team_id`가 가리키는 팀이 삭제됐거나 내가 그 팀의 ACTIVE 팀원이 아니면, 무시하고 B2로 보냅니다(F2).

#### A2. `refresh_token` — 로그인 유지 (F1-2)
목적: 14일 로그인 유지와 로그아웃 즉시 차단을 위해 Refresh 토큰을 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| user_id | BIGINT | ○ | — | FK → users.id |
| token_hash | CHAR(64) | ○ | — | **UNIQUE**. 토큰 원문은 저장하지 않고 SHA-256 해시만 저장 |
| expires_at | DATETIME | ○ | — | 발급 + 14일 |
| revoked_at | DATETIME | | NULL | 무효가 된 시각 |
| created_at | DATETIME | ○ | 현재 | |

- 등록: 로그인할 때, 그리고 재발급할 때마다 새 행을 만듭니다.
- 수정
  - 재발급하면 이전 행의 `revoked_at`을 채웁니다(교체 방식).
  - 로그아웃하면 그 기기의 행만 무효로 합니다.
  - 비밀번호를 재설정하면 그 사람의 모든 행을 무효로 합니다(F1-4 "이전 비밀번호로 로그인 불가"를 지키는 기술 처리).
- 삭제: 만료된 지 지난 행은 예약 작업이 지웁니다.

#### A3. `email_verification_token` — 인증 메일 (F1-3)
목적: 인증 링크의 유효성을 확인하고, 재발송 횟수를 제한하는 근거로 씁니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| user_id | BIGINT | ○ | — | FK → users.id |
| token_hash | CHAR(64) | ○ | — | **UNIQUE** |
| expires_at | DATETIME | ○ | — | 발송 + 24시간 |
| used_at | DATETIME | | NULL | 인증에 쓴 시각 |
| created_at | DATETIME | ○ | 현재 | 발송 시각 |

- 등록: 가입할 때와 다시 보낼 때마다 새 행을 만듭니다.
  - 1분 간격 제한은 그 사람의 가장 최근 `created_at`으로 검사합니다.
  - 하루 5번 제한은 KST 오늘 날짜의 행 수로 검사합니다(F1-3).
- 수정: 인증하면 `used_at`과 `users.email_verified_at`을 한 트랜잭션에서 채웁니다.
- 거부: 만료된 토큰, 이미 사용한 토큰, 이미 인증된 계정
- 삭제: 오래된 행은 예약 작업이 지웁니다.

#### A4. `password_reset_token` — 비밀번호 재설정 (F1-4)
목적: 재설정 링크를 한 번만, 1시간 안에만 쓰게 합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| user_id | BIGINT | ○ | — | FK → users.id |
| token_hash | CHAR(64) | ○ | — | **UNIQUE** |
| expires_at | DATETIME | ○ | — | 발송 + 1시간 |
| used_at | DATETIME | | NULL | 한 번 쓰면 채움 |
| created_at | DATETIME | ○ | 현재 | |

- 등록: 가입된 이메일일 때만 만듭니다. 응답 문구는 가입 여부와 관계없이 같습니다(F1-4).
- 수정: 쓰면 `used_at`을 채우고, `users.password_hash`를 바꾸고, `refresh_token`을 모두 무효로 합니다. 이 셋을 한 트랜잭션에서 처리합니다.

#### A5. `pending_invite` — 인증 전에 기억해 둔 초대 (F1-3, F4-2)
목적: 로그인하지 않았거나 인증하지 않은 사람이 초대 링크로 들어온 경우, 인증을 마치면 자동으로 참여시키기 위해 초대를 기억해 둡니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| user_id | BIGINT | ○ | — | FK → users.id, **UNIQUE**(한 사람당 1개) |
| invite_id | BIGINT | ○ | — | FK → invite.id |
| created_at | DATETIME | ○ | 현재 | |

- 등록과 수정: 새 초대를 열면 기존 행을 덮어씁니다.
- 삭제: 인증한 뒤 자동 참여를 시도하고, 성공이든 실패든 행을 지웁니다. 실패하면 A3에 이유를 보여 줍니다(ui-spec A3).
- 로그인 전에는 사람이 정해지지 않아서, 초대 정보는 화면이 들고 있다가 가입이나 로그인 직후에 이 행을 만듭니다.

---

### B. 팀

#### B1. `team` — 팀 (F3, F14-1, F16)
목적: 팀의 기본 정보와 현재 팀장을 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| name | VARCHAR(30) | ○ | — | 1~30자(0-1 새 정책) |
| capacity | TINYINT | ○ | 6 | **CHECK (capacity BETWEEN 2 AND 10)**(F3) |
| leader_user_id | BIGINT | | NULL | FK → users.id. **팀장은 이 열로만 판단합니다.** NULL인 경우는 팀장 교체가 진행 중일 때뿐입니다(F16 완료 기준) |
| created_by | BIGINT | ○ | — | FK → users.id. 팀을 만든 사람 |
| deleted_at | DATETIME | | NULL | 소프트 삭제 시각 |
| created_at | DATETIME | ○ | 현재 | |
| updated_at | DATETIME | ○ | 현재 | |
| version | INT | ○ | 0 | 낙관적 잠금 |

- 등록 (F3): 한 트랜잭션에서 다음을 만듭니다.
  - `team`(leader = 만든 사람)
  - 만든 사람의 `team_member`
  - `invite`
  - 과제마다 `task`(임시 목록)와 `activity_log`(TASK_CREATED)
  - 인증하지 않은 계정은 만들 수 없습니다.
- 수정
  - 팀장 교체가 확정되면 `leader_user_id`를 바꿉니다(F16-4).
  - 팀장이 내보내지면 NULL로 둡니다(F14-3).
  - v1에는 팀 이름이나 정원을 바꾸는 기능이 없습니다.
- 삭제
  - 팀 삭제 투표가 가결되거나 혼자 남은 팀장이 삭제하면 `deleted_at`을 채웁니다.
  - 팀원 화면에서는 바로 사라집니다. 30일 뒤 예약 작업이 이 팀의 모든 데이터를 자식 테이블부터 실제로 지웁니다(0-3).
  - 정리 작업은 먼저 이 팀을 가리키는 `users.last_team_id`를 NULL로 바꿉니다. FK가 RESTRICT라서 이 순서가 필요합니다.
- 조회: 모든 조회에 `deleted_at IS NULL` 조건을 붙입니다.

#### B2. `invite` — 초대 링크·코드 (F4)
목적: 팀에 참여할 수 있는 링크와 코드, 그리고 유효기간을 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| link_token | CHAR(32) | ○ | — | **UNIQUE**. 추측할 수 없는 난수(링크 주소에 들어감) |
| code | VARCHAR(8) | ○ | — | **UNIQUE**. 사람이 직접 입력하는 코드(예: `K7Q2-MX`) |
| validity | VARCHAR(20) | ○ | 'DAYS_7' | `DAYS_1` / `DAYS_7` / `UNLIMITED`(F3, F4-3) |
| expires_at | DATETIME | | — | UNLIMITED이면 NULL |
| revoked_at | DATETIME | | NULL | 재발급되어 무효가 된 시각 |
| active_flag | TINYINT | | 생성 열 | `IF(revoked_at IS NULL, 1, NULL)` |
| created_at | DATETIME | ○ | 현재 | |
| updated_at | DATETIME | ○ | 현재 | |

- 제약: **UNIQUE (team_id, active_flag)**. 팀마다 쓸 수 있는 초대는 1개입니다.
- 등록: 팀을 만들 때와 재발급할 때 만듭니다. `expires_at` = 지금 + 기간입니다.
- 수정
  - 유효기간을 바꾸면 `validity`를 바꾸고 `expires_at`을 **바꾼 시점부터** 다시 계산합니다(새 정책).
  - 재발급하면 이전 행의 `revoked_at`을 채우고 새 행을 만듭니다. 이전 링크와 코드는 바로 무효가 됩니다(F4-3).
- 참여할 때 확인: 무효가 아님, 만료되지 않음, 팀이 삭제되지 않음. 이어서 `team_member`의 규칙을 확인합니다.
- 권한: 보기, 유효기간 변경, 재발급은 팀장만 할 수 있습니다(0-1). 팀장이 없는 동안은 모든 팀원이 보기만 할 수 있습니다 (사용자 결정 2026-12-23).

#### B3. `team_member` — 팀 참여 (F4-2, F14, F15)
목적: 누가 어느 팀에 참여 중인지, 나갔다면 어떻게 나갔는지, 다시 참여할 수 있는지를 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| user_id | BIGINT | ○ | — | FK → users.id |
| status | VARCHAR(20) | ○ | 'ACTIVE' | `ACTIVE`(참여 중) / `LEFT`(자발적 탈퇴) / `KICKED`(투표로 내보내짐·팀장 내보내기) / `EXPELLED`(배정 제안 미응답 퇴출) |
| joined_at | DATETIME | ○ | 현재 | 이번 참여 시각. 다시 참여하면 새로 적음. 자동 배정에서 "먼저 참여한 사람"의 기준(F15-2) |
| left_at | DATETIME | | NULL | 나간 시각 |
| rejoin_blocked | BOOLEAN | ○ | FALSE | 다시 참여할 수 없으면 TRUE |

- 제약: **UNIQUE (team_id, user_id)**. 팀마다 사람당 한 행입니다(0-1).
- 역할 열은 두지 않습니다. 팀장인지는 `team.leader_user_id`로 판단해서, 팀장 정보가 두 곳에서 어긋나지 않게 합니다.
- 등록: 처음 참여할 때 만듭니다.
  - 확인 순서(F4-2): 초대 유효 → 정원(`ACTIVE` 수 < capacity) → 이미 팀원인지 → 팀 삭제 여부 → `rejoin_blocked`
  - 동시에 참여해서 정원을 넘지 않도록, `team` 행을 잠근(`SELECT … FOR UPDATE`) 뒤 셉니다.
- 다시 참여: `status`가 ACTIVE가 아니고 `rejoin_blocked = FALSE`일 때 다음과 같이 갱신합니다(F4-2).
  - `status='ACTIVE'`
  - `joined_at=지금`
  - `left_at=NULL`
- 나갈 때: 상태별로 다음과 같이 바꿉니다.

  | 나간 방식 | status | rejoin_blocked |
  |---|---|---|
  | 자발적 탈퇴(F15-1) | LEFT | FALSE |
  | 배정 제안 미응답 퇴출(F6-5) | EXPELLED | FALSE |
  | 팀원 내보내기 투표 가결(F14-2) | KICKED | TRUE |
  | 팀장 내보내기(F14-3) | KICKED | FALSE (사용자 결정 2026-12-23) |

  - 나갈 때마다 `MemberExitService`가 완료하지 않은 담당 건을 자동 배정(F15-2)하고 활동 기록을 남깁니다.
- 삭제: 지우지 않습니다. 기록의 "(탈퇴한 팀원)" 표시는 이 행의 status로 정합니다(0-3).

---

### C. 업무

#### C1. `task` — 업무 (F3, F6, F8~F11)
목적: 업무 내용과 업무 전체 상태, 임시 목록 여부를 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| title | VARCHAR(100) | ○ | — | 1~100자(새 정책) |
| description | VARCHAR(2000) | | NULL | 2,000자까지(새 정책) |
| due_date | DATE | | NULL | 등록·수정할 때 오늘(KST) 이후만(F6-1, F6-2) |
| status | VARCHAR(20) | ○ | 'TODO' | 업무 전체 상태 `TODO` / `IN_PROGRESS` / `DONE`(F8) |
| unassigned | BOOLEAN | ○ | TRUE | TRUE = 임시 목록(담당자 없는 업무) |
| created_by | BIGINT | ○ | — | FK → users.id. 등록자 |
| deleted_at | DATETIME | | NULL | 소프트 삭제 시각(F6-3) |
| created_at | DATETIME | ○ | 현재 | "등록한 순" 정렬 기준(F9) |
| updated_at | DATETIME | ○ | 현재 | |
| version | INT | ○ | 0 | 낙관적 잠금 |

- 인덱스: `(team_id, deleted_at, unassigned, due_date)`. 홈·대시보드·칸반 조회용입니다.
- 등록 (F3, F6-1): `status='TODO'`, `unassigned=TRUE`로 만들고 활동 기록(TASK_CREATED)을 남깁니다. 팀장이 배정 제안을 함께 보내면 `assign_offer`도 만듭니다.
- 수정 (F6-2)
  - 팀장, 등록자, 담당자만 제목·설명·마감일을 바꿀 수 있습니다. 완료된 업무도 바꿀 수 있습니다.
  - 수정은 활동 기록에 남기지 않습니다.
- **`status`와 `unassigned`는 직접 바꾸지 않습니다.**
  - 담당 배정이 바뀌는 모든 처리(배정, 상태 변경, 빼기, 거부, 나간 사람 처리)의 같은 트랜잭션에서 `TaskStatusCalculator`만 다시 계산해 저장합니다(0-1).
  - 계산 규칙(F8)
    - 진행 중인 배정이 0건 → `unassigned=TRUE`, `status='TODO'`
    - 전원 TODO → TODO
    - 전원 DONE → DONE
    - 그 밖 → IN_PROGRESS
- 삭제 (F6-3): 팀장과 등록자만 할 수 있습니다. 한 트랜잭션에서 처리합니다.
  - `deleted_at`을 채웁니다.
  - 대기 중인 `assign_request`와 `assign_offer`를 CANCELLED로 바꿉니다.
  - 담당 배정과 활동 기록은 그대로 둡니다. 삭제는 기록하지 않습니다.
- 계산에 쓰는 기준
  - 진행률(F11) = `deleted_at IS NULL AND unassigned = FALSE`인 업무 중 `status='DONE'`의 비율
  - 마감일이 없는 업무는 임박·지연 판정에서 뺍니다.

#### C2. `task_assignment` — 담당자와 담당자별 상태 (F6-4, F6-5, F7, F8, F15)
목적: 누가 어떤 업무를 맡았는지, 담당자별 진행 상태, 어떻게 맡게 됐는지를 저장합니다. 업무량과 기여도를 계산하는 근거입니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| task_id | BIGINT | ○ | — | FK → task.id |
| user_id | BIGINT | ○ | — | FK → users.id |
| status | VARCHAR(20) | ○ | 'TODO' | 담당자별 상태 `TODO` / `IN_PROGRESS` / `DONE`. 완료를 되돌릴 수 있음(F8) |
| source | VARCHAR(20) | ○ | — | 맡게 된 방식: `APPROVED`(담당 요청 승인) / `OFFER`(배정 제안 수락) / `SELF`(팀장 자기 지정) / `AUTO`(자동 배정) / `VOTE`(잠수 투표 가결) |
| assigned_at | DATETIME | ○ | 현재 | |
| status_changed_at | DATETIME | | NULL | 마지막 상태 변경 시각 |
| ended_at | DATETIME | | NULL | 담당이 끝난 시각. NULL이면 지금 담당 중 |
| end_reason | VARCHAR(20) | | NULL | `REMOVED`(팀장이 뺌) / `REFUSED`(자동 배정 거부) / `MEMBER_LEFT`(탈퇴·내보내기·퇴출) |
| active_flag | TINYINT | | 생성 열 | `IF(ended_at IS NULL, 1, NULL)` |
| version | INT | ○ | 0 | 낙관적 잠금 |

- 제약
  - **UNIQUE (task_id, user_id, active_flag)**: 같은 업무를 같은 사람이 동시에 두 번 맡을 수 없습니다.
  - **CHECK**: `(ended_at IS NULL AND end_reason IS NULL) OR (ended_at IS NOT NULL AND end_reason IS NOT NULL)`
- 공동 담당 인원은 제한하지 않습니다(F7-3).
- 등록
  - 담당 요청 승인, 배정 제안 수락, 팀장 자기 지정, 잠수 투표 가결, 자동 배정 때 만들고 `status='TODO'`로 시작합니다.
  - 이미 진행 중인 배정이 있으면 UNIQUE로 거부합니다(F6-5, F7-1 "이미 담당자").
- 수정 (F8)
  - 상태 변경은 본인 또는 팀장(대신 변경)만 할 수 있습니다.
  - 바꿀 때마다 활동 기록(STATUS_CHANGED)을 남깁니다. 팀장이 대신 바꾸면 실제로 바꾼 사람도 남깁니다.
  - 상태를 바꾼 뒤 `task`의 상태를 다시 계산합니다.
- 끝낼 때: 행을 지우지 않고 `ended_at`과 `end_reason`을 채운 뒤 `task`의 상태를 다시 계산합니다.
  - 팀장이 뺌(F6-4): REMOVED
  - 자동 배정을 거부함(F15-3): REFUSED. `source='AUTO'`인 진행 중 배정만 됩니다. 거부는 활동 기록에 남깁니다.
  - 탈퇴·내보내기·퇴출(F15-2)
    - 완료하지 않은 배정만 MEMBER_LEFT로 끝내고, 받을 사람에게 `source='AUTO'`로 새 행을 만듭니다.
    - 받을 사람이 없으면 업무가 임시 목록으로 돌아갑니다.
    - 완료한 배정은 그대로 두고 "(탈퇴한 팀원)"으로 표시합니다.
- 계산에 쓰는 기준
  - **업무량** = 그 사람의 진행 중인 배정 중 `status <> 'DONE'` 건수(F15-2)
  - **기여도** = 그 사람의 `status = 'DONE'` 건수. 끝난 배정도 셉니다. 완료를 되돌리면 빠집니다(F8, F12).
  - 팀원별 현황(F11) = 진행 중인 배정의 담당 수, 진행 중 수, 완료 수
  - 홈의 [거부] 버튼 = `source='AUTO'`이고 진행 중인 배정

#### C3. `assign_offer` — 팀장의 배정 제안 (F6-5)
목적: 팀장이 특정 팀원에게 보낸 업무 제안과 24시간 응답 기한을 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| task_id | BIGINT | ○ | — | FK → task.id |
| user_id | BIGINT | ○ | — | FK → users.id. 제안을 받은 사람 |
| offered_by | BIGINT | ○ | — | FK → users.id. 제안한 팀장 |
| status | VARCHAR(20) | ○ | 'PENDING' | `PENDING` / `ACCEPTED` / `REJECTED` / `EXPIRED`(24시간 미응답) / `CANCELLED`(업무 삭제·대상 탈퇴) |
| expires_at | DATETIME | ○ | — | 만든 시각 + 24시간 |
| responded_at | DATETIME | | NULL | 수락·거절한 시각 |
| created_at | DATETIME | ○ | 현재 | |
| active_flag | TINYINT | | 생성 열 | `IF(status = 'PENDING', 1, NULL)` |

- 제약: **UNIQUE (task_id, user_id, active_flag)**. 같은 업무에 같은 사람에게 대기 중인 제안은 1개입니다(F6-5).
- 등록: 팀장만 보낼 수 있습니다. 받는 사람이 ACTIVE 팀원이 아니거나 이미 담당자면 거부합니다. 한 번에 여러 명에게 보낼 수 있고 (사용자 결정 2026-12-23), 사람마다 한 행입니다.
- 수정: PENDING에서만 바뀝니다.
  - 수락: ACCEPTED로 바꾸고 `task_assignment(source='OFFER')`를 만듭니다.
  - 거절: REJECTED로 바꿉니다. 업무는 그대로입니다.
  - 24시간이 지남(예약 작업): EXPIRED로 바꾸고 받은 사람을 퇴출합니다(`team_member` EXPELLED → 자동 배정 → 활동 기록 MEMBER_EXPELLED). 제안했던 업무는 임시 목록에 그대로 둡니다.

#### C4. `assign_request` — 담당 요청 (F7, F17-1)
목적: 팀원이 업무를 맡겠다는 요청, 팀장의 처리 결과, 12시간 기한을 저장합니다. 요청함(C4)과 잠수 처리(F17)의 근거입니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| task_id | BIGINT | ○ | — | FK → task.id |
| requester_id | BIGINT | ○ | — | FK → users.id |
| status | VARCHAR(20) | ○ | 'PENDING' | `PENDING` / `APPROVED` / `REJECTED` / `CANCELLED`(요청자 취소·업무 삭제·요청자 탈퇴) / `ESCALATED`(12시간이 지나 팀원 투표로 넘어감) |
| requested_at | DATETIME | ○ | 현재 | F17의 12시간 기준 |
| expires_at | DATETIME | ○ | — | requested_at + 12시간 |
| reject_reason | VARCHAR(200) | | NULL | 거절 사유(직접 입력, 선택) (사용자 결정 2026-12-23) |
| handled_by | BIGINT | | NULL | FK → users.id. 승인·거절한 팀장 |
| handled_at | DATETIME | | NULL | |
| active_flag | TINYINT | | 생성 열 | `IF(status = 'PENDING', 1, NULL)` |
| version | INT | ○ | 0 | 승인과 취소·예약 작업이 겹치는 경우 보호 |

- 제약: **UNIQUE (task_id, requester_id, active_flag)**. 같은 업무에 이미 요청 중이면 거부합니다(F7-1).
- 등록: 팀장 외 팀원만 요청할 수 있습니다(0-1). 이미 담당자거나 업무가 삭제됐으면 거부합니다. 임시 목록이 아닌 업무에도 공동 담당 요청을 할 수 있습니다(F7-1).
- 수정: PENDING에서만 바뀝니다.
  - 승인: APPROVED로 바꾸고 `task_assignment(source='APPROVED')`를 만듭니다.
  - 거절: REJECTED로 바꾸고 사유를 저장합니다.
  - 취소: 요청자만 할 수 있습니다. CANCELLED로 바꿉니다(사용자 결정 2026-12-22).
  - 12시간이 지남(예약 작업): ESCALATED로 바꾸고 `vote(purpose='ASSIGN_REQUEST')`를 만들고 `leader_absence`를 기록합니다(F17).
  - 그 투표가 가결되면 `task_assignment(source='VOTE')`를 만듭니다.
- 거절된 뒤 바로 다시 요청할 수 있습니다 (사용자 결정 2026-12-23). 거절 사유는 그 사람의 가장 최근 요청이 REJECTED일 때만 보여 줍니다(다시 요청하거나 담당자가 되면 사라짐).
- 요청, 승인, 거절, 취소는 활동 기록에 남기지 않습니다(F7-3).

---

### D. 팀 운영

#### D1. `team_request` — 팀 삭제·팀원 내보내기 요청 (F14-1, F14-2)
목적: 팀 삭제·팀원 내보내기 요청과 팀장의 접수, 12시간 자동 접수를 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| type | VARCHAR(20) | ○ | — | `DELETE_TEAM` / `KICK_MEMBER` |
| target_user_id | BIGINT | | NULL | FK → users.id. 내보낼 사람 |
| requester_id | BIGINT | ○ | — | FK → users.id |
| status | VARCHAR(20) | ○ | — | `WAITING`(접수 대기) / `VOTING`(투표 중) / `CANCELLED` / `CLOSED`(투표 끝) |
| requested_at | DATETIME | ○ | 현재 | |
| expires_at | DATETIME | | NULL | WAITING이면 requested_at + 12시간. 팀장이 요청했으면 NULL |
| accepted_at | DATETIME | | NULL | 투표가 시작된 시각 |
| accepted_by | BIGINT | | NULL | FK → users.id. 접수한 팀장. accepted_at만 있고 이 값이 NULL이면 12시간이 지나 자동으로 시작된 것 |
| target_key | BIGINT | | 생성 열 | `IF(status IN ('WAITING','VOTING'), COALESCE(target_user_id, 0), NULL)` |

- 제약
  - **CHECK**: `(type = 'KICK_MEMBER' AND target_user_id IS NOT NULL) OR (type = 'DELETE_TEAM' AND target_user_id IS NULL)`
  - **UNIQUE (team_id, type, target_key)**: 같은 대상의 요청이나 투표가 진행 중이면 새 요청을 받지 않습니다(F13, F14-2).
- 등록
  - 팀장이 요청하면 바로 VOTING으로 만들고 `vote`를 생성합니다.
  - 팀원이 요청하면 WAITING으로 만듭니다(F14-1).
  - 내보내기 대상은 팀장이 아니고 본인도 아니어야 합니다(Service에서 검사, F14-2).
  - 혼자 남은 팀장의 팀 삭제는 이 행을 만들지 않고 바로 `team.deleted_at`을 채웁니다(F14-1).
- 수정
  - 접수: 팀장만 할 수 있고, 거부는 없습니다. 접수하면 VOTING으로 바꾸고 `vote`를 만듭니다.
  - 12시간이 지나면(예약 작업) 자동으로 VOTING으로 바꿉니다(F17-1).
  - 취소: WAITING일 때 요청자만 할 수 있습니다(사용자 결정 2026-12-22).
  - 투표가 끝나면 CLOSED로 바꿉니다.

#### D2. `leader_kick_request` — 팀장 내보내기 요청 (F14-3)
목적: 팀원 각자의 팀장 내보내기 요청을 모아, 과반수에 이르면 바로 실행합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| leader_user_id | BIGINT | ○ | — | FK → users.id. 요청 당시 팀장 |
| requester_id | BIGINT | ○ | — | FK → users.id |
| status | VARCHAR(20) | ○ | 'ACTIVE' | `ACTIVE` / `CANCELLED` / `EXPIRED` / `EXECUTED` |
| requested_at | DATETIME | ○ | 현재 | |
| closed_at | DATETIME | | NULL | |
| active_flag | TINYINT | | 생성 열 | `IF(status = 'ACTIVE', 1, NULL)` |

- 제약: **UNIQUE (team_id, leader_user_id, requester_id, active_flag)**. 같은 사람이 같은 요청을 다시 할 수 없습니다(F14-3).
- 등록: 팀장 외 팀원만 할 수 있습니다(0-1).
- 과반수 판정
  - 같은 팀장에 대한 ACTIVE 요청 수 > (팀장을 뺀 ACTIVE 팀원 수) ÷ 2 가 되는 순간, 한 트랜잭션에서 다음을 처리합니다.
  - 모든 ACTIVE 요청을 EXECUTED로 바꿉니다.
  - 팀장의 `team_member`를 KICKED로, `team.leader_user_id`를 NULL로 바꿉니다.
  - `leader_election(trigger_type='LEADER_KICKED')`을 시작합니다.
  - 팀장이었던 사람의 업무를 자동 배정하고 활동 기록(LEADER_KICKED)을 남깁니다.
- 기한: 같은 팀장에 대한 ACTIVE 요청 중 가장 이른 `requested_at` + 24시간입니다. 지나면 모두 EXPIRED로 바꿉니다(F14-3, 예약 작업).
- 취소: 과반수에 이르기 전까지 요청자가 자기 요청을 CANCELLED로 바꿀 수 있습니다(사용자 결정 2026-12-22).

#### D3. `vote` — 투표 (F13)
목적: 팀 삭제·팀원 내보내기, 팀장을 대신하는 담당 요청 처리, 팀장 선출이 함께 쓰는 투표의 진행 상태와 결과를 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| purpose | VARCHAR(20) | ○ | — | `DELETE_TEAM` / `KICK_MEMBER` / `ASSIGN_REQUEST` / `LEADER_ELECTION` |
| kind | VARCHAR(20) | ○ | — | `YES_NO`(찬반) / `CANDIDATE`(후보 선택) |
| team_request_id | BIGINT | | NULL | FK → team_request.id |
| assign_request_id | BIGINT | | NULL | FK → assign_request.id |
| election_id | BIGINT | | NULL | FK → leader_election.id |
| round | TINYINT | ○ | 1 | 1 = 본투표, 2 = 재투표 |
| parent_vote_id | BIGINT | | NULL | FK → vote.id. 재투표가 가리키는 원래 투표 |
| stage | VARCHAR(20) | ○ | 'OPEN' | `OPEN`(투표 중) / `RECONFIRM`(동률 재확인) / `DECIDING`(최종 결정 대기) / `CLOSED` |
| deadline | DATETIME | ○ | — | 지금 단계의 마감 시각 |
| result | VARCHAR(20) | | NULL | `PASSED` / `REJECTED` / `NO_RESPONSE`(응답자 0명이라 부결) / `ELECTED` |
| yes_count | INT | ○ | 0 | 마감할 때 확정한 찬성 수 |
| no_count | INT | ○ | 0 | 마감할 때 확정한 반대 수 |
| elected_user_id | BIGINT | | NULL | FK → users.id. 선출된 사람 |
| decided_by | BIGINT | | NULL | FK → users.id. 최종 결정을 한 팀장. 팀장이 없어 자동 결정됐으면 NULL |
| started_at | DATETIME | ○ | 현재 | |
| closed_at | DATETIME | | NULL | |
| version | INT | ○ | 0 | 예약 작업과 투표가 겹치는 경우 보호 |

- 제약
  - **CHECK (투표 대상)**: `team_request_id`, `assign_request_id`, `election_id` 중 정확히 하나만 NOT NULL입니다.
  - **CHECK (대상과 목적 일치)**
    - DELETE_TEAM·KICK_MEMBER ↔ team_request_id
    - ASSIGN_REQUEST ↔ assign_request_id
    - LEADER_ELECTION ↔ election_id, kind=CANDIDATE
- 인덱스: `(stage, deadline)`. 기한이 지난 투표를 찾는 예약 작업용입니다.
- 마감 시간(features 0-2)

  | 투표 | 마감 |
  |---|---|
  | 팀 삭제·팀원 내보내기 | 최대 24시간 |
  | 잠수로 넘어온 담당 요청 | 24시간 |
  | 팀장 선출 | 팀장이 정한 1~24시간(자동 시작이면 24시간) |
  | 재확인 | 6시간 |
  | 재투표 | 12시간 |

- 진행 규칙(F13)
  1. **OPEN**: 투표권자 전원이 투표하거나 deadline이 되면 집계합니다. 무효가 된 표와 응답하지 않은 사람은 뺍니다. 응답자가 0명이면 NO_RESPONSE(부결)입니다.
  2. **동률**이면 같은 행을 RECONFIRM으로 바꾸고 `deadline`을 +6시간으로 합니다. 투표한 사람은 표를 바꿀 수 있습니다.
  3. RECONFIRM이 끝나도 **동률**이면 이 행을 CLOSED로 닫고, `round=2`, `parent_vote_id`를 채운 **새 행**을 만듭니다(12시간, 투표권자 전원).
  4. 재투표도 **동률**이면 DECIDING으로 바꿉니다.
     - 팀장이 있으면 팀장이 결정합니다(`decided_by`).
     - 팀장이 없는 투표는 자동으로 결정합니다. 잠수·팀장 공백이면 요청자의 의견대로, 선출이면 먼저 지원한 후보로 정합니다.
  5. 결과가 나오면 대상 기능을 실행하고 활동 기록(VOTE_RESULT)을 남깁니다.
- 개인별 표는 API로 내보내지 않고 집계 숫자만 보여 줍니다(F13).

#### D4. `vote_voter` — 투표권자 명단 (F13)
목적: 투표를 시작한 시점의 투표권자를 고정해서, "투표권자 전원 투표 시 마감"과 "투표권 확인"의 근거로 씁니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| vote_id | BIGINT | ○ | — | FK → vote.id |
| user_id | BIGINT | ○ | — | FK → users.id |
| removed_at | DATETIME | | NULL | 투표 중 탈퇴해서 명단에서 빠진 시각 |

- 제약: **PK (vote_id, user_id)**
- 등록: 투표를 만들 때 한꺼번에 넣습니다(ACTIVE 팀원 기준).

  | 투표 | 투표권자 |
  |---|---|
  | 팀 삭제 | 전원(팀장 포함) |
  | 팀원 내보내기 | 대상자를 뺀 전원 |
  | 잠수로 넘어온 담당 요청 | 팀장을 뺀 전원 |
  | 팀장 선출 | 전원 |
  | 재투표 | 원래 투표의 투표권자 전원 |

- 수정: 투표 중에 탈퇴하면 `removed_at`을 채우고, 그 사람의 `ballot`을 무효로 합니다(F13).

#### D5. `ballot` — 표 (F13)
목적: 투표권자 한 사람의 표를 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| vote_id | BIGINT | ○ | — | |
| user_id | BIGINT | ○ | — | |
| choice | VARCHAR(10) | | NULL | `YES` / `NO` (찬반 투표) |
| candidate_user_id | BIGINT | | NULL | FK → users.id (후보 선택 투표) |
| voted_at | DATETIME | ○ | 현재 | |
| changed_at | DATETIME | | NULL | 재확인 단계에서 표를 바꾼 시각 |
| invalidated_at | DATETIME | | NULL | 투표 중 탈퇴해서 무효가 된 시각 |

- 제약
  - **FK (vote_id, user_id) → vote_voter (vote_id, user_id)**: 투표권자만 투표할 수 있습니다.
  - **UNIQUE (vote_id, user_id)**: 한 사람 한 표입니다.
  - **CHECK**: `(choice IS NOT NULL AND candidate_user_id IS NULL) OR (choice IS NULL AND candidate_user_id IS NOT NULL)`
- 등록: `vote.stage = 'OPEN'`일 때만 만듭니다. 마감된 투표면 거부합니다(E6).
- 수정: `vote.stage = 'RECONFIRM'`일 때만 기존 표를 바꿀 수 있습니다. 새 표는 만들 수 없습니다.
- 후보 선택 투표의 `candidate_user_id`는 그 선출의 `election_candidate`에 있어야 합니다(Service에서 검사).

#### D6. `leader_election` — 팀장 교체 절차 (F16)
목적: 팀장 교체의 시작 이유, 지원 기간, 진행 단계, 결과를 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| trigger_type | VARCHAR(20) | ○ | — | `LEADER_REQUEST`(팀장이 시작) / `ABSENCE`(잠수 2회 이상) / `LEADER_KICKED`(팀장 내보내기) |
| previous_leader_id | BIGINT | | NULL | FK → users.id. 시작할 때의 팀장. 내보내진 경우에도 기록 |
| vote_hours | TINYINT | ○ | 24 | **CHECK (vote_hours BETWEEN 1 AND 24)**. 팀장이 시작하면 팀장이 정하고, 자동 시작이면 24 |
| status | VARCHAR(20) | ○ | 'APPLYING' | `APPLYING`(지원 중) / `NOMINATING`(지명 중) / `VOTING`(선출 투표 중) / `DONE` / `CANCELLED` |
| apply_deadline | DATETIME | ○ | — | 시작 + 12시간. 연장되면 +12시간 |
| new_leader_id | BIGINT | | NULL | FK → users.id. 확정된 새 팀장 |
| created_at | DATETIME | ○ | 현재 | |
| closed_at | DATETIME | | NULL | |
| active_flag | TINYINT | | 생성 열 | `IF(status IN ('APPLYING','NOMINATING','VOTING'), 1, NULL)` |

- 제약: **UNIQUE (team_id, active_flag)**. 팀마다 진행 중인 교체는 1개입니다.
- 등록: 팀장이 시작하거나(F16-1), 잠수 2회 이상(F17-2) 또는 팀장 내보내기(F14-3)로 자동으로 시작합니다.
- 지원 마감(예약 작업, F16-2)
  - 지원자 1명: DONE으로 바꾸고 바로 확정합니다.
  - 지원자 2명 이상: VOTING으로 바꾸고 `vote(kind='CANDIDATE')`를 만듭니다.
  - 지원자 0명 + 팀장 있음: NOMINATING으로 바꿉니다. 지명을 모두 거절하면 CANCELLED입니다.
  - 지원자 0명 + 팀장 없음: `apply_deadline`을 +12시간으로 연장합니다.
- 확정(F16-4): `new_leader_id`와 `team.leader_user_id`를 바꾸고 활동 기록(LEADER_CHANGED)을 남깁니다. 기존 팀장은 이제 탈퇴할 수 있습니다.

#### D7. `election_candidate` — 지원자 (F16-2)
목적: 다음 팀장 지원자와 지원 순서(동률일 때 먼저 지원한 후보)를 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| election_id | BIGINT | ○ | — | FK → leader_election.id |
| user_id | BIGINT | ○ | — | FK → users.id |
| applied_at | DATETIME | ○ | 현재 | 먼저 지원한 순서의 기준 |

- 제약: **UNIQUE (election_id, user_id)**
- 등록: `status='APPLYING'`이고 `apply_deadline` 전일 때, 팀장 외 ACTIVE 팀원만 지원할 수 있습니다(0-1).
- 탈퇴하면 지원도 빠집니다. 행을 지우거나 Service에서 걸러 냅니다.

#### D8. `election_nomination` — 지명 (F16-2)
목적: 지원자가 0명이고 기존 팀장이 있을 때, 팀장이 지명한 사람과 그 응답을 저장합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| election_id | BIGINT | ○ | — | FK → leader_election.id |
| nominee_id | BIGINT | ○ | — | FK → users.id |
| status | VARCHAR(20) | ○ | 'PENDING' | `PENDING` / `ACCEPTED` / `REJECTED` |
| nominated_at | DATETIME | ○ | 현재 | |
| responded_at | DATETIME | | NULL | |
| expires_at | DATETIME | ○ | — | 지명 + 12시간. 지나면 예약 작업이 REJECTED로 바꿉니다 (사용자 결정 2026-12-23) |
| active_flag | TINYINT | | 생성 열 | `IF(status = 'PENDING', 1, NULL)` |

- 제약: **UNIQUE (election_id, active_flag)**. 한 번에 대기 중인 지명은 1개입니다.
- 규칙
  - 수락하면 확정합니다(D6).
  - 거절하면 팀장이 다시 지명합니다.
  - 지명할 사람이 남지 않으면 교체를 CANCELLED로 바꿉니다(F16-2).

#### D9. `leader_absence` — 팀장 잠수 기록 (F17-2)
목적: 잠수 횟수를 세어, 최근 14일에 2회 이상이면 팀장 교체를 자동으로 시작합니다.

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| leader_user_id | BIGINT | ○ | — | FK → users.id |
| started_at | DATETIME | ○ | — | 어떤 요청이 처음으로 12시간을 넘긴 시각 |
| ended_at | DATETIME | | NULL | 팀장이 다시 활동한 시각 |
| active_flag | TINYINT | | 생성 열 | `IF(ended_at IS NULL, 1, NULL)` |

- 제약: **UNIQUE (team_id, leader_user_id, active_flag)**. 끝나지 않은 잠수는 1건만 있습니다. 그 사이에 다른 요청이 12시간을 넘겨도 1회로 셉니다(F17-2).
- 등록: 요청이 12시간을 넘겨 투표나 자동 접수로 넘어갈 때(예약 작업) 만듭니다. 만든 뒤 최근 14일의 행 수가 2 이상이면 `leader_election(trigger_type='ABSENCE')`를 시작합니다.
- 수정
  - 팀장이 다시 활동하면 `ended_at`을 채웁니다. 활동의 예: 담당 요청 승인·거절, 운영 요청 접수
  - 팀장의 자기 지정도 '다시 활동'으로 봅니다(Q14 AI 판단, 사용자 위임 2026-12-28).

---

### E. 기록

#### E1. `activity_log` — 활동 기록 (F12, F18)
목적: 기여도와 팀 운영 분쟁의 근거로, 정해진 사건을 시간순으로 남깁니다. **추가만 하고 고치거나 지우지 않습니다**(0-3).

| 열 | 자료형 | 필수 | 기본값 | 제약·설명 |
|---|---|:-:|---|---|
| id | BIGINT | ○ | AUTO | PK |
| team_id | BIGINT | ○ | — | FK → team.id |
| category | VARCHAR(20) | ○ | — | `TASK`(업무 진행, F12) / `TEAM`(팀 운영, F18) |
| event_type | VARCHAR(30) | ○ | — | 아래 표 |
| actor_user_id | BIGINT | | NULL | FK → users.id. 행동한 사람. 예약 작업이 처리했으면 NULL |
| on_behalf_of_user_id | BIGINT | | NULL | FK → users.id. 팀장이 대신 바꿨을 때 원래 담당자(F8) |
| task_id | BIGINT | | NULL | FK → task.id. 업무가 소프트 삭제돼도 남음 |
| task_title | VARCHAR(100) | | NULL | 기록할 때의 업무 제목 사본 |
| target_user_id | BIGINT | | NULL | FK → users.id. 대상자(참여·탈퇴·내보내진 사람, 새 팀장 등) |
| vote_id | BIGINT | | NULL | FK → vote.id |
| detail | JSON | | NULL | 추가 내용. 예: `{"from":"IN_PROGRESS","to":"DONE"}`, `{"yes":1,"no":3}`, `{"autoAssigned":2}` |
| created_at | DATETIME | ○ | 현재 | |

- 인덱스: `(team_id, created_at)`. 활동 기록 화면(C7)에서 최신순으로 50개씩 불러옵니다.
- 기록하는 사건(F12, F18)

  | category | event_type | 사건 |
  |---|---|---|
  | TASK | `TASK_CREATED` | 업무 등록(팀 생성 시 과제 포함) |
  | TASK | `STATUS_CHANGED` | 담당자별 상태 변경(완료, 완료 되돌리기 포함) |
  | TASK | `AUTO_ASSIGN_REFUSED` | 자동 배정 거부 |
  | TEAM | `MEMBER_JOINED` | 참여 |
  | TEAM | `MEMBER_LEFT` | 자발적 탈퇴 |
  | TEAM | `MEMBER_KICKED` | 팀원 내보내기(투표 가결) |
  | TEAM | `LEADER_KICKED` | 팀장 내보내기 |
  | TEAM | `MEMBER_EXPELLED` | 배정 제안 미응답 자동 퇴출 |
  | TEAM | `LEADER_CHANGED` | 팀장 교체 확정 |
  | TEAM | `VOTE_RESULT` | 투표 결과 |

- 기록하지 않는 것
  - 업무 수정·삭제
  - 담당 요청·승인·거절·요청 취소(F6-2, F6-3, F7-3)
  - 팀장의 자기 지정(Q13 AI 판단, 사용자 위임 2026-12-28)
- 규칙
  - UPDATE와 DELETE를 하지 않습니다. Entity에 Hibernate `@Immutable`을 붙이고 setter를 두지 않습니다.
  - 실제로 지우는 경우는 팀이 30일 뒤 정리될 때뿐입니다.
  - "(탈퇴한 팀원)" 표시는 조회할 때 그 사람의 `team_member.status`로 정합니다. 기록 자체는 바꾸지 않습니다(0-3).
  - 삭제된 업무는 `task_title`로 이름만 보여 주고 링크는 걸지 않습니다(ui-spec C7).

---

## 3. 주요 처리와 테이블 변화

| 처리 | 바뀌는 테이블 (한 트랜잭션) |
|---|---|
| 팀 생성(F3) | `team` + `team_member` + `invite` + `task`(과제 수만큼) + `activity_log` |
| 초대로 참여(F4-2) | `team`(잠금) → `team_member` 추가·갱신 + `activity_log`(MEMBER_JOINED) |
| 담당 요청 승인(F7-3) | `assign_request` → APPROVED, `task_assignment` 추가, `task` 다시 계산 |
| 팀장 자기 지정(F7-4) | `task_assignment(SELF)` 추가, `task` 다시 계산 |
| 상태 변경(F8) | `task_assignment.status`, `task` 다시 계산, `activity_log`(STATUS_CHANGED) |
| 업무 삭제(F6-3) | `task.deleted_at`, 대기 중인 `assign_request`·`assign_offer` → CANCELLED |
| 배정 제안 미응답(F6-5, 예약 작업) | `assign_offer` → EXPIRED, `team_member` → EXPELLED, 나간 사람 처리*, `activity_log` |
| 담당 요청 12시간 경과(F17-1) | `assign_request` → ESCALATED, `vote`·`vote_voter` 추가, `leader_absence` 추가 또는 유지 |
| 팀원 내보내기 가결(F14-2) | `vote` → CLOSED, `team_request` → CLOSED, `team_member` → KICKED·rejoin_blocked, 나간 사람 처리*, `activity_log` 2건 |
| 팀장 내보내기 과반(F14-3) | `leader_kick_request` → EXECUTED, `team_member` → KICKED, `team.leader_user_id` = NULL, `leader_election` 추가, 나간 사람 처리*, `activity_log` |
| 자발적 탈퇴(F15-1) | `team_member` → LEFT, 나간 사람 처리*, `vote_voter.removed_at`·`ballot.invalidated_at`(진행 중인 투표), `activity_log` |
| 팀 삭제 가결(F14-1) | `team.deleted_at`, `activity_log`(VOTE_RESULT) → 30일 뒤 정리 작업 |

\* **나간 사람 처리**(F15-2, `MemberExitService`)
- 그 사람의 완료하지 않은 진행 중 배정을 MEMBER_LEFT로 끝냅니다.
- 배정마다 받을 사람을 고릅니다. 기준: 그 업무의 공동 담당자 제외 → 업무량 → 기여도 → 먼저 참여한 순서
- 받을 사람이 있으면 `task_assignment(AUTO)`를 추가하고, 없으면 업무가 임시 목록으로 돌아갑니다. 어느 쪽이든 `task`를 다시 계산합니다.
- 그 사람의 대기 중인 `assign_request`와 `assign_offer`는 CANCELLED로 바꿉니다.

---

## 4. 프로토타입 가상 데이터로 본 예시

프로토타입(2026-12-22 기준, 팀 "캡스톤 디자인 3조")을 테이블 행으로 옮기면 다음과 같습니다.

**team**

| id | name | capacity | leader_user_id |
|---|---|---|---|
| 1 | 캡스톤 디자인 3조 | 6 | 1 (김민지) |

**team_member** (5 / 6명)

| team_id | user_id | status |
|---|---|---|
| 1 | 1 김민지 | ACTIVE |
| 1 | 2 이서준 | ACTIVE |
| 1 | 3 박하은 | ACTIVE |
| 1 | 4 최도윤 | ACTIVE |
| 1 | 5 정유나 | ACTIVE |

**task와 task_assignment** (홈 화면 일부)

| task | due_date | task.status | unassigned | task_assignment (user, status, source) |
|---|---|---|---|---|
| 자료 조사 보고서 | 2026-12-24 | IN_PROGRESS | FALSE | 이서준 IN_PROGRESS · 박하은 TODO (공동 담당) |
| 설문 문항 정리 | 2026-12-28 | TODO | FALSE | 이서준 TODO, source=AUTO → 홈에 "자동 배정됨" + [거부] |
| 발표 자료 목차 | 2026-12-30 | DONE | FALSE | 이서준 DONE |
| 참고 문헌 정리 | 2026-12-29 | TODO | TRUE | 없음. `assign_request` 2건 PENDING(박하은, 이서준) |
| 최종 보고서 표지 디자인 | NULL | TODO | TRUE | 없음 |
| 중간 발표 리허설 일정 잡기 | 2026-12-26 | TODO | TRUE | 없음. `assign_offer` → 이서준 PENDING (응답 기한 표시) |

**팀 운영**

| 프로토타입 표시 | 저장되는 행 |
|---|---|
| 정유나 내보내기 투표 진행 중 | `team_request(KICK_MEMBER, target=정유나, requester=최도윤, VOTING)` + `vote(KICK_MEMBER, OPEN)` + `vote_voter` 4명 |
| 박하은 내보내기 요청 · 접수 대기 | `team_request(KICK_MEMBER, target=박하은, requester=이서준, WAITING)` |
| 팀장 내보내기 "요청 1명 / 과반 3명" | `leader_kick_request(requester=이서준, ACTIVE)` 1건. 과반 = 팀장을 뺀 4명의 과반 → 3명 |
| 다음 팀장 지원(지원자 박하은) | `leader_election(APPLYING)` + `election_candidate(박하은)` |

※ 프로토타입에는 같은 대상(정유나)이 C4에서는 '접수 대기', C6·C8에서는 '투표 중'으로 나옵니다. DB에서는 `team_request`의 UNIQUE 제약 때문에 둘 중 하나만 있을 수 있습니다. 프로토타입을 고칠 때 맞춰야 합니다.

---

## 5. 테이블로 만들지 않는 것
- **policies.md에만 있는 규칙**(적용하지 않음)
  - 업무 취소 상태와 취소 사유
  - 업무 규모(소·중·대)
  - 담당자 1명 제한
  - 팀 최종 마감일과 D-day
  - 동시 편집 경고 문구(동시 요청 보호는 `version`으로 함)
- **v1 범위 밖**(prd 3-4, 6장): 업무 댓글, 파일 첨부, 이메일·푸시 알림, 소셜 로그인 계정
- **회원 탈퇴**: v1 기능이 아니라서 `users`를 지우는 흐름이 없습니다.
- **로그인 세션 테이블**: JWT를 쓰므로 spring-session 테이블은 만들지 않습니다.
- **인증 메일 발송 기록 테이블**: `email_verification_token.created_at`으로 대신합니다.
- **계산값**: 진행률, 업무량, 기여도, 배지 수, D-n, 남은 시간은 저장하지 않고 계산합니다. 예외는 0-1의 `task.status`·`unassigned`입니다.

---

## 6. 남은 확인 사항

| # | 내용 | 영향을 받는 곳 |
|---|---|---|
| ~~Q2~~ | 결정됨 (사용자 결정 2026-12-23). `docs/api-spec.md` 4-1 | |
| ~~Q4~~ | 결정됨 (사용자 결정 2026-12-23). `docs/api-spec.md` 4-1 | |
| ~~Q7~~ | 결정됨 (사용자 결정 2026-12-23). `docs/api-spec.md` 4-1 | |
| ~~Q8~~ | 결정됨 (사용자 결정 2026-12-23). `docs/api-spec.md` 4-1 | |
| ~~Q9~~ | 결정됨 (사용자 결정 2026-12-23). `docs/api-spec.md` 4-1 | |
| ~~Q13~~ | 결정됨(AI 판단, 사용자 위임 2026-12-28): 남기지 않음 | `activity_log.event_type` 추가 없음 |
| ~~Q14~~ | 결정됨(AI 판단, 사용자 위임 2026-12-28): '다시 활동'으로 봄 | 자기 지정 때도 `leader_absence.ended_at`을 채움 |
| ~~D1~~ | 결정됨: 팀장 내보내기(F14-3)로 내보내진 사람은 초대를 받으면 팀원으로 다시 참여할 수 있습니다 (사용자 결정 2026-12-23) | `team_member.rejoin_blocked = FALSE` |

Q2~Q14의 원래 질문은 `docs/ui-spec.md` 9-1에 있습니다.
