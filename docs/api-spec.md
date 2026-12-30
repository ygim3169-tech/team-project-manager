# 팀플랜 v1 REST API 명세

> **이 문서의 범위**: 첫 버전(v1) 개발에 필요한 REST API를 적었습니다. 각 API의 화면, 요청, 응답, 오류, 권한, 입력 검증이 들어 있습니다.
>
> **기준 문서**
>
> | 문서 | 기준이 되는 내용 |
> |---|---|
> | `docs/features.md` | 기능 규칙. 이 문서와 다르면 features.md가 맞습니다 |
> | `docs/ui-spec.md` | 화면 |
> | `docs/erd.md` | 테이블 |
> | `docs/architecture.md` | 구조와 기술 결정 |
>
> **적용하지 않는 문서**: `docs/policies.md` (사용자 결정 2026-12-22). 그래서 업무 취소 상태, 업무 규모, 담당자 1명 제한, 팀 최종 마감일 API는 없습니다.
>
> **아직 없는 것**: 실제 코드(Controller, DTO)는 만들지 않았습니다.
>
> **예시 데이터**: 프로토타입과 같습니다. 팀은 "캡스톤 디자인 3조"(teamId 1), 사용자는 이서준(userId 2), 기준 시각은 2026-12-22 18:00 KST입니다.
>
> 팀원 userId: 1 김민지(팀장), 2 이서준, 3 박하은, 4 최도윤, 5 정유나

---

## 0. 공통 규칙

### 0-1. 형식
- **기본 경로**: `/api`. 팀 안의 자원은 `/api/teams/{teamId}/...` 아래에 둡니다.
- **요청·응답**: JSON(`Content-Type: application/json`)
  - 필드 이름은 camelCase입니다. 테이블 열과의 대응은 3장에 있습니다.
- **시각**: KST 오프셋을 붙인 ISO-8601 문자열입니다. 예: `"2026-12-22T18:00:00+09:00"`
- **날짜**: 마감일은 `"YYYY-MM-DD"` 문자열입니다.
- **상태 값**: 영문 대문자 코드 문자열로, DB에 저장된 값과 같습니다(예: `"IN_PROGRESS"`).
- **NULL**
  - "NULL 가능" 필드는 값이 없으면 `null`로 보냅니다. 필드를 빼지 않습니다.
  - 목록이 비면 `[]`입니다.
- **조회 응답의 `serverTime`**: 모든 조회 응답에 서버 현재 시각을 넣습니다. 화면은 이 값으로 남은 시간을 셉니다(architecture 5-4).
- **ID**: 모두 숫자(`long`)입니다. 초대 링크 토큰만 문자열입니다.

### 0-2. 인증
- **로그인 방식**: JWT입니다(architecture 9장 T1~T3).
- **Access 토큰**
  - 로그인과 재발급의 응답 본문으로 줍니다.
  - 요청할 때 `Authorization: Bearer <accessToken>` 헤더에 붙입니다.
  - 유효시간은 30분입니다(설정값).
- **Refresh 토큰**
  - 쿠키로 주고받습니다: `refresh_token`, HttpOnly, Secure, SameSite=Strict, Path=`/api/auth`
  - 유효기간은 14일이고, 재발급할 때마다 새 토큰으로 바뀝니다.
- **401을 받으면** 화면이 `POST /api/auth/refresh`를 한 번 시도합니다.
  - 성공: 원래 요청을 다시 보냅니다.
  - 실패: A1 로그인 화면으로 갑니다(E3).
- **인증 표시**: API마다 아래 셋 중 하나를 적습니다.

| 표시 | 뜻 |
|---|---|
| 없음 | 로그인하지 않아도 됩니다 |
| 로그인 | Access 토큰이 필요합니다. 이메일 인증은 필요 없습니다 |
| 인증 회원 | Access 토큰과 이메일 인증이 모두 필요합니다(F1-3) |

### 0-3. 팀 API의 공통 검사 (모든 `/api/teams/{teamId}/...`)

차례대로 검사하고, 처음 걸린 오류를 돌려줍니다.

| 순서 | 검사 | 실패 응답 |
|---|---|---|
| 1 | Access 토큰이 있고 유효한지 | 401 `UNAUTHENTICATED` |
| 2 | 이메일 인증을 마쳤는지 | 403 `EMAIL_NOT_VERIFIED` |
| 3 | 팀이 있고 내가 그 팀에 참여한 적이 있는지 | 404 `NOT_FOUND` (참여한 적이 없는 팀은 있는지조차 알리지 않습니다) |
| 4 | 팀이 삭제되지 않았고, 내가 지금 ACTIVE 팀원인지 | 410 `NOT_A_MEMBER`. **사유(내보내짐, 퇴출, 팀 삭제)는 알리지 않습니다** (사용자 결정 2026-12-23, Q11) |
| 5 | API별 권한(features 0-1 권한표) | 403 `FORBIDDEN` |
| 6 | 입력값 | 400 `VALIDATION_FAILED` |
| 7 | 대상의 현재 상태 | 409 (0-5의 코드) |

- 팀장인지는 `team.leader_user_id`로만 판단합니다(erd B1).
- 화면의 버튼 표시와 관계없이 서버가 다시 검사합니다(F5).

### 0-4. 오류 응답 형식

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력값을 확인해 주세요.",
  "fieldErrors": [
    { "field": "title", "code": "REQUIRED", "message": "제목을 입력해 주세요." }
  ],
  "retryAfter": null
}
```

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| code | string | ○ | 오류 코드(0-5) |
| message | string | ○ | 화면에 그대로 보여 줄 수 있는 한국어 문구 |
| fieldErrors | array | ○ | 400일 때 입력란별 오류. 그 밖에는 `[]` |
| fieldErrors[].field | string | ○ | 입력란 이름. 목록 안이면 `assignments[1].title`처럼 적습니다 |
| fieldErrors[].code | string | ○ | `REQUIRED` / `TOO_LONG` / `TOO_SHORT` / `INVALID_FORMAT` / `OUT_OF_RANGE` / `PAST_DATE` / `NOT_A_TEAM_MEMBER` / `NOT_ALLOWED_TARGET` |
| fieldErrors[].message | string | ○ | 입력란 아래에 보여 줄 문구 |
| retryAfter | string(시각) | NULL 가능 | 429일 때 다시 시도할 수 있는 시각 |

### 0-5. 오류 코드

| HTTP | code | 경우 | 화면 (ui-spec 6장) |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 입력 형식·길이·범위 오류 | 입력란 아래, 입력값 유지 |
| 401 | `UNAUTHENTICATED` | Access 토큰이 없거나 만료됨 | refresh 시도 → 실패하면 E3 |
| 401 | `INVALID_CREDENTIALS` | 이메일이나 비밀번호가 틀림(어느 쪽인지 알리지 않음) | A1 |
| 401 | `REFRESH_INVALID` | Refresh 토큰이 없거나 만료·무효 | E3 → A1 |
| 403 | `EMAIL_NOT_VERIFIED` | 이메일 미인증 | E5 → A3 |
| 403 | `FORBIDDEN` | 권한 없음 | E2 |
| 404 | `NOT_FOUND` | 없는 팀·업무·요청·투표, 또는 볼 수 없는 팀 | E1 |
| 404 | `INVITE_INVALID` | 없는 링크·코드, 만료됨, 재발급되어 무효 | B1 예외 |
| 404 | `TOKEN_INVALID` | 인증·재설정 링크가 없음 | A3, A5 |
| 409 | `ALREADY_HANDLED` | 요청·제안·지명이 이미 처리·취소·만료됨 | E6 |
| 409 | `TASK_DELETED` | 업무가 삭제됨 | E6 "삭제된 업무입니다" |
| 409 | `REQUESTER_LEFT` | 요청자가 팀을 나감 | E6 |
| 409 | `TARGET_LEFT` | 대상 팀원이 팀을 나감 | E6 |
| 409 | `ALREADY_ASSIGNEE` | 이미 그 업무의 담당자임(다른 사람이 먼저 지정한 경우 포함) | E6 |
| 409 | `DUPLICATE_PENDING` | 같은 요청·제안이 이미 대기 중임 | E6 |
| 409 | `VOTE_IN_PROGRESS` | 같은 대상의 요청이나 투표가 진행 중임 | "같은 대상의 투표가 진행 중입니다" + [투표 보기] |
| 409 | `VOTE_CLOSED` | 투표가 마감됐거나 지금 단계에서 할 수 없는 동작 | E6 "이미 마감된 투표입니다" |
| 409 | `ALREADY_VOTED` | 이미 투표함 | E6 |
| 409 | `ELECTION_IN_PROGRESS` | 팀장 교체가 이미 진행 중임 | E6 |
| 409 | `EXPIRED` | 기한이 지남(배정 제안, 인증·재설정 링크) | E6 / A3 / A5 |
| 409 | `ALREADY_USED` | 이미 사용한 인증·재설정 링크 | A3 / A5 |
| 409 | `VERSION_CONFLICT` | 다른 사람이 먼저 업무를 고침 | E6 → 다시 불러오기 |
| 409 | `EMAIL_TAKEN` | 이미 가입된 이메일 | A2 입력란 아래 |
| 409 | `ALREADY_VERIFIED` | 이미 인증된 계정 | A3 |
| 409 | `CAPACITY_FULL` | 팀 정원이 가득 참 | B1 예외 |
| 409 | `ALREADY_MEMBER` | 이미 그 팀의 팀원임 | B1 예외 [팀으로 가기] |
| 409 | `REJOIN_BLOCKED` | 투표로 내보내진 사람이라 다시 참여할 수 없음 | B1 예외 |
| 409 | `TEAM_DELETED` | 초대받은 팀이 삭제됨 | B1 예외 |
| 409 | `LEADER_CANNOT_LEAVE` | 팀장은 교체를 마친 뒤에만 나갈 수 있음 | C8 안내 |
| 410 | `NOT_A_MEMBER` | 팀원이 아니게 됨(사유 없음, Q11) | E4 → B2 |
| 429 | `LOGIN_LOCKED` | 5번 연속 실패해서 10분 동안 잠김 | A1 (`retryAfter` 표시) |
| 429 | `RESEND_LIMIT` | 인증 메일 재발송 1분 간격 또는 하루 5번 초과 | A3 (`retryAfter` 표시) |
| 503 | `MAIL_SEND_FAILED` | 메일을 보내지 못함 | E7 |
| 500 | `INTERNAL_ERROR` | 서버 오류 | E7 |

### 0-6. 입력 검증 공통 규칙 (features 0-5, F1-1)
- **공백 처리**: 모든 글자 입력은 앞뒤 공백을 지운 뒤 검사합니다. 공백만 있으면 입력하지 않은 것으로 봅니다.
- **길이 기준**: 글자 수는 화면에 보이는 글자 하나를 1자로 셉니다. 한글과 영문 모두 1자입니다.

| 입력 | 규칙 | 오류 code |
|---|---|---|
| email | 이메일 형식, 255자까지. 소문자로 바꿔서 저장·비교 | `REQUIRED`, `INVALID_FORMAT` |
| password, newPassword | 8자 이상, 영문과 숫자를 각각 1자 이상 포함, 100자까지 | `REQUIRED`, `TOO_SHORT`, `INVALID_FORMAT` |
| displayName | 2~20자 | `REQUIRED`, `TOO_SHORT`, `TOO_LONG` |
| team name | 1~30자 | `REQUIRED`, `TOO_LONG` |
| capacity | 정수 2~10 | `OUT_OF_RANGE` |
| inviteValidity, validity | `DAYS_1` / `DAYS_7` / `UNLIMITED` | `INVALID_FORMAT` |
| title (업무·과제) | 1~100자 | `REQUIRED`, `TOO_LONG` |
| description | 2,000자까지 | `TOO_LONG` |
| dueDate | `YYYY-MM-DD`, 오늘(KST) 또는 그 이후 | `INVALID_FORMAT`, `PAST_DATE` |
| rejectReason | 200자까지 | `TOO_LONG` |
| voteHours | 정수 1~24 | `OUT_OF_RANGE` |
| 팀원 ID 목록 | 그 팀의 ACTIVE 팀원 | `NOT_A_TEAM_MEMBER` |

### 0-7. 공통 객체
여러 응답에 같은 모양으로 들어가는 객체입니다.

**UserRef**: 사람 한 명

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| userId | long | ○ | | `users.id` |
| displayName | string | ○ | | `users.display_name` |
| left | boolean | ○ | 지금 이 팀의 팀원이 아니면 true. 화면은 "(탈퇴한 팀원)"을 덧붙입니다(features 0-3) | `team_member.status <> 'ACTIVE'` |

**Due**: 마감일과 그 표시

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| dueDate | string(날짜) | NULL 가능 | `task.due_date` |
| dueLabel | string | NULL 가능 | 마감까지 `"D-6"`, 당일 `"D-0"`, 지난 뒤 `"지연 1일"`. 마감일이 없거나 업무가 완료됐으면 null |
| dueLevel | string | ○ | `NONE`(마감일 없음·완료) / `NORMAL`(D-4 이상) / `WARN`(D-2·D-3) / `DANGER`(D-1·D-0) / `OVERDUE`(지연). KST 기준으로 서버 `KstClock`이 계산합니다(features 0-2) |

**AssigneeRef**: 업무의 담당자 한 명

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| user | UserRef | ○ | | `task_assignment.user_id` |
| status | string | ○ | 담당자별 상태 `TODO` / `IN_PROGRESS` / `DONE` | `task_assignment.status` |
| autoAssigned | boolean | ○ | 자동 배정으로 받은 건 | `task_assignment.source = 'AUTO'` |

**TaskRow**: 목록의 업무 한 줄

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| taskId | long | ○ | | `task.id` |
| title | string | ○ | | `task.title` |
| status | string | ○ | 업무 전체 상태 `TODO` / `IN_PROGRESS` / `DONE` | `task.status` |
| unassigned | boolean | ○ | true면 담당자 없는 업무(임시 목록) | `task.unassigned` |
| due | Due | ○ | | |
| assignees | AssigneeRef[] | ○ | 지금 담당 중인 사람만(`ended_at IS NULL`). 담당한 순서대로 | `task_assignment` |
| createdBy | UserRef | ○ | 등록자 | `task.created_by` |

### 0-8. 버튼 가능 여부 (`can`)
- 화면마다 버튼을 그릴 수 있도록 서버가 권한과 상태를 계산해서 `can` 객체로 줍니다.
  - 예: `"can": { "edit": true, "delete": false }`
- 권한이 있는데 지금 상태 때문에 막힌 경우에는 `blockedReason`에 오류 코드(0-5)를 줍니다.
- 화면은 `can`이 false이고 `blockedReason`이 없으면 버튼을 숨기고, `blockedReason`이 있으면 비활성으로 두고 이유를 보여 줍니다(Q5 AI 판단, 사용자 위임 2026-12-28).
- `can`은 화면 표시용입니다. 동작 API는 서버가 다시 검사합니다.

### 0-9. 목록 나누기
- 활동 기록(D-5)만 `cursor`와 `size`로 나눠 받습니다.
- 그 밖의 목록은 전체를 한 번에 줍니다.
  - 예: 홈의 '다른 사람 업무'는 처음 10줄만 보여 주지만(ui-spec 1-3), 자르는 것은 화면이 합니다.
  - 그룹 머리의 개수는 전체 개수입니다.

### 0-10. 동시 요청
- 같은 요청이 두 번 처리되지 않게 서버가 막습니다(erd 0-2). 막을 일의 예: 이중 승인, 이중 투표, 예약 작업과 사용자 동작의 겹침
- 늦게 도착한 쪽은 409 `ALREADY_HANDLED` 등을 받습니다.
- 업무 수정만 `version`을 주고받습니다(C-3). 다른 동작은 서버가 상태로 판단합니다.
- 서버 처리 (사용자 결정 2026-12-29)
  - `task`, `task_assignment`, `assign_request`는 JPA `@Version`(erd 0-2)을 씁니다. 업무의 `version`은 내용 수정뿐 아니라 담당자별 상태 변경·담당 변경·삭제로도 올라갑니다. 그래서 수정 화면을 연 사이에 상태만 바뀌어도 E-3은 409 `VERSION_CONFLICT`가 되고, 화면은 최신 내용을 다시 불러옵니다.
  - 같은 업무를 동시에 바꾸다 DB 잠금 충돌(교착 상태 등)이 나면 늦은 쪽은 409 `VERSION_CONFLICT`를 받습니다. 그 요청은 저장되지 않았습니다.
  - 같은 요청이 동시에 두 번 저장되려 하면(DB UNIQUE) 늦은 쪽은 그 API의 409(`DUPLICATE_PENDING`, `ALREADY_HANDLED`, `ALREADY_ASSIGNEE`)를 받습니다.

---

## 1. API 목록

| # | 기능 | 화면 | 메서드 · URL | 인증 · 권한 |
|---|---|---|---|---|
| **A. 계정** |||||
| A-1 | F1-1 가입 | A2 | `POST /api/auth/signup` | 없음 |
| A-2 | F1-2 로그인 | A1 | `POST /api/auth/login` | 없음 |
| A-3 | F1-2 Access 토큰 재발급 | 모든 화면 | `POST /api/auth/refresh` | Refresh 쿠키 |
| A-4 | F1-2 로그아웃 | C0, B2 | `POST /api/auth/logout` | Refresh 쿠키 |
| A-5 | F1-2, F2 내 정보 | 접속 직후 | `GET /api/auth/me` | 로그인 |
| A-6 | F1-3 이메일 인증 | A3 | `POST /api/auth/verify-email` | 없음 |
| A-7 | F1-3 인증 메일 다시 보내기 | A3 | `POST /api/auth/verify-email/resend` | 로그인(미인증) |
| A-8 | F1-4 재설정 메일 요청 | A4 | `POST /api/auth/password-reset/request` | 없음 |
| A-9 | F1-4 새 비밀번호 설정 | A5 | `POST /api/auth/password-reset/confirm` | 없음 |
| **B. 팀 선택·생성** |||||
| B-1 | F2 내 팀 목록 | B2, C0 팀 전환 | `GET /api/me/teams` | 인증 회원 |
| B-2 | F2 마지막에 본 팀 저장 | B2, C0 | `PUT /api/me/last-team` | 인증 회원 |
| B-3 | F3 팀 만들기 | B3 | `POST /api/teams` | 인증 회원 |
| **C. 초대·참여** |||||
| C-1 | F4-2 초대 링크 정보 | B1 | `GET /api/invites/{token}` | 없음(로그인하면 내 상태도 줌) |
| C-2 | F4-2 링크로 참여 | B1 | `POST /api/invites/{token}/join` | 로그인 |
| C-3 | F4-2 코드로 참여 | B2 | `POST /api/invites/join-by-code` | 인증 회원 |
| C-4 | F4-1 초대 정보 보기 | C8 ② | `GET /api/teams/{teamId}/invite` | 팀장. 팀장이 없는 동안은 모든 팀원 |
| C-5 | F4-3 유효기간 변경 | C8 ② | `PATCH /api/teams/{teamId}/invite` | 팀장 |
| C-6 | F4-3 재발급 | C8 ② | `POST /api/teams/{teamId}/invite/reissue` | 팀장 |
| **D. 팀 화면 조회** |||||
| D-1 | 배너·배지 (30초 폴링) | C0 | `GET /api/teams/{teamId}/summary` | 팀원 |
| D-2 | F9 홈 | C1 | `GET /api/teams/{teamId}/home` | 팀원 |
| D-3 | F11 대시보드 | C5 | `GET /api/teams/{teamId}/dashboard` | 팀원 |
| D-4 | N1 칸반 `[선택]` | C9 | `GET /api/teams/{teamId}/kanban` | 팀원 |
| D-5 | F12, F18 활동 기록 | C7 | `GET /api/teams/{teamId}/activity` | 팀원 |
| D-6 | 팀 화면 | C8 | `GET /api/teams/{teamId}` | 팀원 |
| **E. 업무** |||||
| E-1 | F6-1 업무 등록 (+ 배정 제안) | C3 | `POST /api/teams/{teamId}/tasks` | 팀원. 배정 제안은 팀장만 |
| E-2 | 업무 상세 | C2 | `GET /api/teams/{teamId}/tasks/{taskId}` | 팀원 |
| E-3 | F6-2 업무 수정 | C3 | `PATCH /api/teams/{teamId}/tasks/{taskId}` | 팀장, 등록자, 담당자 |
| E-4 | F6-3 업무 삭제 | C2 | `DELETE /api/teams/{teamId}/tasks/{taskId}` | 팀장, 등록자 |
| E-5 | F6-4 담당자 빼기 | C2 | `DELETE /api/teams/{teamId}/tasks/{taskId}/assignees/{userId}` | 팀장 |
| E-6 | F6-5 배정 제안 보내기 | C2 | `POST /api/teams/{teamId}/tasks/{taskId}/offers` | 팀장 |
| E-7 | F6-5 배정 제안 수락 | C1 ①, C2 | `POST /api/teams/{teamId}/offers/{offerId}/accept` | 제안받은 본인 |
| E-8 | F6-5 배정 제안 거절 | C1 ①, C2 | `POST /api/teams/{teamId}/offers/{offerId}/reject` | 제안받은 본인 |
| **F. 담당** |||||
| F-1 | F7-1 담당 요청 | C1 ③, C2 | `POST /api/teams/{teamId}/tasks/{taskId}/assign-requests` | 팀장 외 팀원 |
| F-2 | F7-1 담당 요청 취소 | C1 ③, C2 | `DELETE /api/teams/{teamId}/assign-requests/{requestId}` | 요청한 본인 |
| F-3 | F7-2 요청함 | C4 | `GET /api/teams/{teamId}/inbox` | 팀장 |
| F-4 | F7-3 담당 요청 승인 | C4 | `POST /api/teams/{teamId}/assign-requests/{requestId}/approve` | 팀장 |
| F-5 | F7-3 담당 요청 거절 | C4 | `POST /api/teams/{teamId}/assign-requests/{requestId}/reject` | 팀장 |
| F-6 | F7-4 팀장의 자기 지정 | C1 ③, C2 | `POST /api/teams/{teamId}/tasks/{taskId}/self-assign` | 팀장 |
| F-7 | F8 담당자별 상태 변경 | C1 ②, C2, C9 | `PATCH /api/teams/{teamId}/tasks/{taskId}/assignees/{userId}/status` | 담당자 본인, 팀장(대신 변경) |
| F-8 | F15-3 자동 배정 거부 | C1 ②, C2 | `POST /api/teams/{teamId}/tasks/{taskId}/assignees/me/refuse` | 자동 배정받은 본인 |
| **G. 팀 운영** |||||
| G-1 | F14-1, F14-2 팀 삭제·팀원 내보내기 요청 | C8 ①⑤ | `POST /api/teams/{teamId}/team-requests` | 팀원 |
| G-2 | F14 요청 취소 | C8 ①⑤ | `DELETE /api/teams/{teamId}/team-requests/{requestId}` | 요청한 본인 |
| G-3 | F14 요청 접수 (투표 시작) | C4 | `POST /api/teams/{teamId}/team-requests/{requestId}/accept` | 팀장 |
| G-4 | F14-3 팀장 내보내기 요청 | C8 ③ | `POST /api/teams/{teamId}/leader-kick` | 팀장 외 팀원 |
| G-5 | F14-3 팀장 내보내기 요청 취소 | C8 ③ | `DELETE /api/teams/{teamId}/leader-kick` | 요청한 본인 |
| G-6 | F15-1 탈퇴 미리 보기 | C8 ⑤ | `GET /api/teams/{teamId}/leave/preview` | 팀원 |
| G-7 | F15-1 팀 나가기 | C8 ⑤ | `POST /api/teams/{teamId}/leave` | 팀장 외 팀원 |
| **H. 투표** |||||
| H-1 | F13 투표 목록 | C6 | `GET /api/teams/{teamId}/votes` | 팀원 |
| H-2 | F13 투표하기 | C6 | `POST /api/teams/{teamId}/votes/{voteId}/ballots` | 투표권자 |
| H-3 | F13 재확인 중 표 바꾸기 | C6 | `PUT /api/teams/{teamId}/votes/{voteId}/ballots/me` | 그 투표에 투표한 사람 |
| H-4 | F13 최종 결정 | C6 | `POST /api/teams/{teamId}/votes/{voteId}/decide` | 팀장 |
| **I. 팀장 교체** |||||
| I-1 | F16-1 교체 시작 | C8 ④ | `POST /api/teams/{teamId}/leader-election` | 팀장 |
| I-2 | F16-2 다음 팀장 지원 | C6 | `POST /api/teams/{teamId}/leader-election/apply` | 팀장 외 팀원 |
| I-3 | F16-2 지명 | C6 | `POST /api/teams/{teamId}/leader-election/nominations` | 팀장 |
| I-4 | F16-2 지명 수락 | C6 | `POST /api/teams/{teamId}/leader-election/nominations/{nominationId}/accept` | 지명받은 본인 |
| I-5 | F16-2 지명 거절 | C6 | `POST /api/teams/{teamId}/leader-election/nominations/{nominationId}/reject` | 지명받은 본인 |

**API가 없는 기능**
- F17(잠수 처리), 각종 기한 만료, 팀 30일 정리는 서버 예약 작업이 처리합니다. 결과는 D-1, H-1, D-5 조회에 나타납니다.
- F10 필터는 D-2(`others`), D-3(`member`), D-4(`members`)의 Query Parameter입니다.
- 팀장 교체의 선출 투표(F16-3)는 H-2를 함께 씁니다.

---

## 2. API 상세

각 API는 같은 순서로 적습니다.
1. 화면
2. 권한
3. 요청
4. 응답
5. 예시
6. 실패
7. 처리

표의 "필수" 열
- 요청 표: ○ = 꼭 보내야 함
- 응답 표: ○ = 항상 값이 있음, "NULL 가능" = `null`일 수 있음

### A. 계정

#### A-1. 가입 `POST /api/auth/signup`
- **화면**: A2 회원가입 (F1-1). 초대 링크로 온 경우 B1 → A2.
- **권한**: 없음
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| email | string | ○ | 0-6 email | `users.email` |
| password | string | ○ | 0-6 password | `users.password_hash`(BCrypt로 바꿔 저장) |
| displayName | string | ○ | 2~20자 | `users.display_name` |
| inviteToken | string | | B1에서 온 경우 초대 링크 토큰. 유효하지 않으면 무시합니다(가입은 진행) | `pending_invite.invite_id` |

- **Response 201**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| userId | long | ○ | |
| email | string | ○ | 저장된(소문자) 이메일 |
| displayName | string | ○ | |
| emailVerified | boolean | ○ | 항상 false |
| verificationMailSent | boolean | ○ | 인증 메일 발송에 성공했는지. false면 A3에서 [다시 보내기]를 안내합니다(F1-3 "메일 발송 실패") |
| pendingInviteSaved | boolean | ○ | 초대를 기억해 뒀는지 |

```json
// 요청
{ "email": "seojun@example.com", "password": "teamplan2026", "displayName": "이서준", "inviteToken": "a8f3k2m9q7x1c5v0b4n6z8w2e1r3t5y7" }
// 201
{ "userId": 2, "email": "seojun@example.com", "displayName": "이서준", "emailVerified": false, "verificationMailSent": true, "pendingInviteSaved": true }
```

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 형식 오류, 비밀번호 규칙 미달(`fieldErrors`) |
| 409 | `EMAIL_TAKEN` | 이미 가입된 이메일 |

- **처리**
  - 한 트랜잭션에서 `users`, `email_verification_token`(+24시간), `pending_invite`(있으면)를 만듭니다.
  - 메일은 커밋한 뒤 보냅니다.
  - 가입한 뒤 바로 로그인하지 않습니다. 화면은 A2 → A1로 가거나, 같은 입력으로 A-2를 부릅니다.

#### A-2. 로그인 `POST /api/auth/login`
- **화면**: A1 (F1-2)
- **권한**: 없음. 미인증 계정도 로그인할 수 있습니다(F1-2 2).
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 |
|---|---|:-:|---|
| email | string | ○ | 소문자로 바꿔 비교 |
| password | string | ○ | 빈 값 금지 |

- **Response 200**: 본문 + `Set-Cookie: refresh_token=...; HttpOnly; Secure; SameSite=Strict; Path=/api/auth; Max-Age=1209600`

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| accessToken | string | ○ | JWT |
| accessTokenExpiresAt | string(시각) | ○ | |
| me | Me | ○ | A-5와 같은 모양 |

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIyIn0.sig",
  "accessTokenExpiresAt": "2026-12-22T18:30:00+09:00",
  "me": { "userId": 2, "email": "seojun@example.com", "displayName": "이서준", "emailVerified": true, "lastTeamId": 1 }
}
```

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 빈 값 |
| 401 | `INVALID_CREDENTIALS` | 이메일이나 비밀번호가 틀림. 없는 이메일도 같은 응답입니다 |
| 429 | `LOGIN_LOCKED` | 5번 연속 실패해서 잠김. `retryAfter` = `users.locked_until` |

- **처리**
  - 실패하면 `failed_login_count`를 1 늘립니다. 5가 되면 `locked_until` = 지금 + 10분으로 하고, 횟수를 0으로 되돌립니다.
  - 성공하면 횟수를 0으로 되돌리고 `refresh_token` 행을 만듭니다.

#### A-3. Access 토큰 재발급 `POST /api/auth/refresh`
- **화면**: 모든 화면(새로 고침, 401을 받은 뒤). `lib/api.ts`가 부릅니다.
- **권한**: Refresh 쿠키. Request Body는 없습니다.
- **Response 200**: `{ "accessToken": "...", "accessTokenExpiresAt": "..." }` + 새 Refresh 쿠키
- **실패**: 401 `REFRESH_INVALID`(쿠키 없음, 만료, 무효, 이미 교체된 토큰). 이때 쿠키를 지웁니다.
- **처리**
  - 받은 토큰 행의 `revoked_at`을 채우고, 새 행을 만듭니다(교체 방식, erd A2).
  - 이미 교체된 토큰이 다시 들어오면 탈취로 보고 그 사람의 Refresh 토큰을 모두 무효로 합니다.

#### A-4. 로그아웃 `POST /api/auth/logout`
- **화면**: C0 상단바, B2 [로그아웃]
- **권한**: Refresh 쿠키(없어도 성공으로 응답)
- **Response 204**: 본문 없음. 쿠키를 지웁니다. 화면은 메모리의 Access 토큰을 버립니다.
- **처리**: 그 기기의 `refresh_token.revoked_at`을 채웁니다.

#### A-5. 내 정보 `GET /api/auth/me`
- **화면**: 접속 직후 첫 화면 결정(architecture 6-1), A3, C0 상단바
- **권한**: 로그인
- **Response 200** (Me)

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| userId | long | ○ | | `users.id` |
| email | string | ○ | | `users.email` |
| displayName | string | ○ | | `users.display_name` |
| emailVerified | boolean | ○ | | `users.email_verified_at IS NOT NULL` |
| lastTeamId | long | NULL 가능 | 마지막에 본 팀. 그 팀이 삭제됐거나 내가 ACTIVE 팀원이 아니면 null(F2) | `users.last_team_id` |
| lastTeamLost | boolean | ○ | `last_team_id`가 있었는데 접근할 수 없어서 null이 된 경우 true. B2 상단 안내 "이전에 보던 팀에 더 이상 접근할 수 없습니다."에 씁니다. 사유는 주지 않습니다(Q11) | |
| pendingInviteTeamName | string | NULL 가능 | 미인증 상태에서 기억해 둔 초대의 팀 이름. A3 안내용 | `pending_invite` → `invite.team_id` → `team.name` |
| serverTime | string(시각) | ○ | | |

```json
{ "userId": 2, "email": "seojun@example.com", "displayName": "이서준", "emailVerified": true, "lastTeamId": 1, "lastTeamLost": false, "pendingInviteTeamName": null, "serverTime": "2026-12-22T18:00:00+09:00" }
```

- **화면 이동 규칙**
  - `emailVerified=false` → A3
  - `lastTeamId`가 있음 → C1
  - 없음 → B2

#### A-6. 이메일 인증 `POST /api/auth/verify-email`
- **화면**: A3 (메일 링크 `http://localhost:3000/verify-email?token=...`로 열린 화면이 부름, F1-3)
- **권한**: 없음. 메일을 다른 브라우저에서 열 수도 있으므로 로그인하지 않아도 됩니다.
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 |
|---|---|:-:|---|
| token | string | ○ | 메일 링크의 토큰 원문. 서버는 해시로 찾습니다 |

- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| verified | boolean | ○ | 항상 true |
| autoJoin | object | NULL 가능 | 기억해 둔 초대가 있었을 때만 |
| autoJoin.result | string | ○ | `JOINED` / `FAILED` |
| autoJoin.teamId | long | NULL 가능 | JOINED일 때 |
| autoJoin.teamName | string | NULL 가능 | |
| autoJoin.failCode | string | NULL 가능 | FAILED일 때 `INVITE_INVALID` / `CAPACITY_FULL` / `ALREADY_MEMBER` / `TEAM_DELETED` / `REJOIN_BLOCKED`. A3에 이유를 보여 줍니다 |

```json
{ "verified": true, "autoJoin": { "result": "JOINED", "teamId": 1, "teamName": "캡스톤 디자인 3조", "failCode": null } }
```

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 404 | `TOKEN_INVALID` | 없는 토큰 |
| 409 | `EXPIRED` | 24시간이 지남 → A3 [다시 보내기] |
| 409 | `ALREADY_USED` / `ALREADY_VERIFIED` | 이미 쓴 링크 / 이미 인증된 계정 |

- **처리**
  - 한 트랜잭션에서 `used_at`과 `users.email_verified_at`을 채웁니다.
  - 이어서 `pending_invite`가 있으면 C-2와 같은 참여 검사로 참여를 시도하고, 성공이든 실패든 행을 지웁니다(erd A5).

#### A-7. 인증 메일 다시 보내기 `POST /api/auth/verify-email/resend`
- **화면**: A3 [다시 보내기]
- **권한**: 로그인(미인증 계정). Request Body는 없습니다.
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| sentAt | string(시각) | ○ | |
| nextAvailableAt | string(시각) | ○ | 다음에 보낼 수 있는 시각(+1분) |
| remainingToday | int | ○ | 오늘(KST) 남은 횟수(하루 5번) |

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 409 | `ALREADY_VERIFIED` | 이미 인증됨 |
| 429 | `RESEND_LIMIT` | 1분 안에 다시 요청, 또는 하루 5번 초과. `retryAfter` |
| 503 | `MAIL_SEND_FAILED` | 발송 실패. 횟수에서 빼지 않습니다 |

#### A-8. 재설정 메일 요청 `POST /api/auth/password-reset/request`
- **화면**: A4 (F1-4)
- **권한**: 없음
- **Request Body**: `email` string ○ (0-6 email)
- **Response 202**: 항상 같은 본문입니다. 가입하지 않은 이메일도 같은 응답이라 가입 여부가 드러나지 않습니다(F1-4).
  ```json
  { "message": "입력한 이메일로 재설정 링크를 보냈습니다." }
  ```
- **실패**: 400 `VALIDATION_FAILED`(형식 오류)
- **처리**
  - 가입된 이메일이면 `password_reset_token`(+1시간)을 만들고 메일을 보냅니다.
  - 발송에 실패해도 응답은 같습니다. 오류는 서버 로그에만 남깁니다.

#### A-9. 새 비밀번호 설정 `POST /api/auth/password-reset/confirm`
- **화면**: A5
- **권한**: 없음
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 |
|---|---|:-:|---|
| token | string | ○ | 메일 링크의 토큰 |
| newPassword | string | ○ | 0-6 password |

- **Response 204**: 화면은 A1로 갑니다.
- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 비밀번호 규칙 미달 |
| 404 | `TOKEN_INVALID` | 없는 토큰 |
| 409 | `EXPIRED` | 1시간이 지남 |
| 409 | `ALREADY_USED` | 이미 쓴 링크 |

- **처리**: 한 트랜잭션에서 `used_at`, `users.password_hash`, 그 사람의 모든 `refresh_token` 무효화를 처리합니다(erd A4). 잠금 횟수도 0으로 되돌립니다.

---

### B. 팀 선택·생성

#### B-1. 내 팀 목록 `GET /api/me/teams`
- **화면**: B2 팀 카드, C0 팀 전환 드롭다운 (F2, ui-spec 1-3 "응답 필요 N건")
- **권한**: 인증 회원
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| teams | array | ○ | 내가 ACTIVE 팀원인 삭제되지 않은 팀. 응답 필요가 있는 팀이 먼저, 그다음 팀 이름 순 | `team_member`, `team` |
| teams[].teamId | long | ○ | | `team.id` |
| teams[].name | string | ○ | | `team.name` |
| teams[].role | string | ○ | `LEADER` / `MEMBER` | `team.leader_user_id = 나` |
| teams[].memberCount | int | ○ | ACTIVE 팀원 수 | `team_member` 개수 |
| teams[].capacity | int | ○ | | `team.capacity` |
| teams[].pendingCount | int | ○ | 응답 필요 N건 = 받은 배정 제안 + 아직 하지 않은 투표 + (팀장이면) 처리할 요청 | 계산 |
| teams[].hasOffer | boolean | ○ | 배정 제안이 있으면 true → 배지 빨강, 아니면 보라 | `assign_offer` PENDING |
| serverTime | string(시각) | ○ | | |

```json
{
  "teams": [
    { "teamId": 1, "name": "캡스톤 디자인 3조", "role": "MEMBER", "memberCount": 5, "capacity": 6, "pendingCount": 2, "hasOffer": true }
  ],
  "serverTime": "2026-12-22T18:00:00+09:00"
}
```

- **실패**: 403 `EMAIL_NOT_VERIFIED`

#### B-2. 마지막에 본 팀 저장 `PUT /api/me/last-team`
- **화면**: B2 팀 카드 선택, C0 팀 전환
- **권한**: 인증 회원, 그 팀의 ACTIVE 팀원
- **Request Body**: `teamId` long ○
- **Response 204**
- **실패**: 404 `NOT_FOUND`, 410 `NOT_A_MEMBER`
- **DB**: `users.last_team_id`

#### B-3. 팀 만들기 `POST /api/teams`
- **화면**: B3 (F3)
- **권한**: 인증 회원. 만든 사람이 팀장이 됩니다.
- **Request Body**

| 필드 | 자료형 | 필수 | 기본값 | 검증 | DB |
|---|---|:-:|---|---|---|
| name | string | ○ | | 1~30자 | `team.name` |
| capacity | int | | 6 | 2~10 | `team.capacity` |
| inviteValidity | string | | `DAYS_7` | `DAYS_1` / `DAYS_7` / `UNLIMITED` | `invite.validity` |
| assignments | array | | `[]` | 0개 이상. 행마다 아래 검증 | `task` 행 |
| assignments[].title | string | ○ | | 1~100자 | `task.title` |
| assignments[].description | string | | null | 2,000자까지 | `task.description` |
| assignments[].dueDate | string(날짜) | | null | 오늘 이후 | `task.due_date` |

- **Response 201**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| teamId | long | ○ | 화면은 그 팀 C1로 이동하고 "팀원을 초대하세요" 안내를 띄웁니다 |
| taskCount | int | ○ | 만든 과제 수 |

```json
// 요청
{ "name": "캡스톤 디자인 3조", "capacity": 6, "inviteValidity": "DAYS_7",
  "assignments": [ { "title": "자료 조사 보고서", "description": "주제 관련 선행 연구 5편 이상", "dueDate": "2026-12-24" } ] }
// 201
{ "teamId": 1, "taskCount": 1 }
```

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | `fieldErrors`의 `field`: `name`, `capacity`, `assignments[0].title`, `assignments[0].dueDate` 등 |
| 403 | `EMAIL_NOT_VERIFIED` | 미인증 |

- **처리**: 한 트랜잭션에서 다음을 만들고, `users.last_team_id`도 새 팀으로 바꿉니다(erd B1).
  - `team`(leader = 나)
  - `team_member`
  - `invite`
  - 과제마다 `task`(`unassigned=TRUE`)와 `activity_log`(TASK_CREATED)

---

### C. 초대·참여

#### C-1. 초대 링크 정보 `GET /api/invites/{token}`
- **화면**: B1 (F4-2). 링크 주소 `http://localhost:3000/invite/{token}`
- **권한**: 없음. Access 토큰이 있으면 내 상태까지 검사합니다.
- **Path Variable**: `token` string ○ (32자) → `invite.link_token`
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| teamName | string | ○ | |
| memberCount | int | ○ | |
| capacity | int | ○ | |
| viewer | string | ○ | `GUEST`(비로그인) / `UNVERIFIED`(로그인, 미인증) / `VERIFIED` → B1 버튼 상태 |
| joinable | boolean | ○ | 지금 [참여하기]를 보여 줄 수 있는지 |
| blockedCode | string | NULL 가능 | `CAPACITY_FULL` / `TEAM_DELETED` / `ALREADY_MEMBER` / `REJOIN_BLOCKED`. 뒤의 둘은 로그인한 경우에만 검사합니다 |
| teamId | long | NULL 가능 | `ALREADY_MEMBER`일 때만. [팀으로 가기]에 씁니다 |

```json
{ "teamName": "캡스톤 디자인 3조", "memberCount": 5, "capacity": 6, "viewer": "VERIFIED", "joinable": true, "blockedCode": null, "teamId": null }
```

- **실패**: 404 `INVITE_INVALID`. 없는 토큰, 만료, 재발급되어 무효인 경우 모두 같은 문구입니다(B1 첫 번째 예외).

#### C-2. 링크로 참여 `POST /api/invites/{token}/join`
- **화면**: B1 [참여하기]. 로그인 직후 B1로 돌아와서 부르기도 합니다.
- **권한**: 로그인
  - 미인증이면 참여시키지 않고 초대를 기억합니다(F1-3, F4-2).
- **Path Variable**: `token` string ○
- **Request Body**: 없음
- **Response 200**: `{ "teamId": 1 }` → 그 팀 C1
- **미인증일 때 403**

  ```json
  { "code": "EMAIL_NOT_VERIFIED", "message": "이메일 인증을 마치면 자동으로 참여됩니다.", "fieldErrors": [], "retryAfter": null, "pendingInviteSaved": true }
  ```

- **실패** (F4-2 검사 순서대로)

| HTTP | code | 경우 |
|---|---|---|
| 404 | `INVITE_INVALID` | 초대 무효·만료 |
| 409 | `CAPACITY_FULL` | 정원 초과 |
| 409 | `ALREADY_MEMBER` | 이미 팀원. 본문에 `teamId` |
| 409 | `TEAM_DELETED` | 팀 삭제됨 |
| 409 | `REJOIN_BLOCKED` | 팀원 내보내기 투표로 내보내진 사람 |

- **처리**
  - `team` 행을 잠근 뒤 ACTIVE 수를 셉니다(erd B3).
  - `team_member`를 추가하거나 다시 참여로 갱신합니다.
    - 다시 참여할 수 있는 사람: 자발적 탈퇴, 미응답 퇴출, 팀장 내보내기로 나간 사람(사용자 결정 2026-12-23)
  - `activity_log`(MEMBER_JOINED)를 남기고, `users.last_team_id`를 그 팀으로 바꿉니다.

#### C-3. 코드로 참여 `POST /api/invites/join-by-code`
- **화면**: B2 초대 코드 입력란 [참여]
- **권한**: 인증 회원
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| code | string | ○ | 공백과 `-`를 지우고 대문자로 바꿔 비교 | `invite.code` |

- **Response 200**: `{ "teamId": 1 }`
- **실패**: C-2와 같습니다. 문구는 입력란 아래에 보여 줍니다(B2).

#### C-4. 초대 정보 보기 `GET /api/teams/{teamId}/invite`
- **화면**: C8 ② (F4-1)
- **권한**: 팀장. **팀장이 없는 동안에는 모든 팀원이 볼 수 있습니다** (사용자 결정 2026-12-23, Q9)
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| inviteUrl | string | ○ | `{프론트 주소}/invite/{link_token}` | `invite.link_token` |
| code | string | ○ | 표시용. 예: `K7Q2-MX` | `invite.code` |
| validity | string | ○ | `DAYS_1` / `DAYS_7` / `UNLIMITED` | `invite.validity` |
| expiresAt | string(시각) | NULL 가능 | 무기한이면 null | `invite.expires_at` |
| canEdit | boolean | ○ | 유효기간 변경·재발급 가능 여부(팀장일 때만 true) | |
| serverTime | string(시각) | ○ | | |

```json
{ "inviteUrl": "http://localhost:3000/invite/a8f3k2m9q7x1c5v0b4n6z8w2e1r3t5y7", "code": "K7Q2-MX", "validity": "DAYS_7", "expiresAt": "2026-12-27T09:00:00+09:00", "canEdit": false, "serverTime": "2026-12-22T18:00:00+09:00" }
```

- **실패**: 403 `FORBIDDEN`(팀장이 있는데 팀원이 요청)

#### C-5. 유효기간 변경 `PATCH /api/teams/{teamId}/invite`
- **화면**: C8 ② [유효기간 변경] (F4-3)
- **권한**: 팀장. 팀장이 없는 동안은 아무도 바꿀 수 없습니다(Q9).
- **Request Body**: `validity` string ○ (`DAYS_1` / `DAYS_7` / `UNLIMITED`)
- **Response 200**: C-4와 같은 모양
- **실패**: 400 `VALIDATION_FAILED`, 403 `FORBIDDEN`
- **처리**: `expires_at`을 **바꾼 시점부터** 다시 계산합니다. 링크와 코드는 그대로입니다(사용자 결정 2026-12-23).

#### C-6. 재발급 `POST /api/teams/{teamId}/invite/reissue`
- **화면**: C8 ② [재발급] → 확인 창
- **권한**: 팀장
- **Request Body**: 없음. 유효기간은 기존 값을 그대로 씁니다.
- **Response 200**: C-4와 같은 모양(새 링크와 코드)
- **실패**: 403 `FORBIDDEN`
- **처리**
  - 기존 행의 `revoked_at`을 채우고 새 행을 만듭니다. 기존 링크와 코드는 바로 무효입니다.
  - 기존 초대를 가리키던 `pending_invite`는 그대로 두되, 인증한 뒤 참여할 때 `INVITE_INVALID`로 실패합니다.

---

### D. 팀 화면 조회

#### D-1. 배너·배지 `GET /api/teams/{teamId}/summary`
- **화면**: C0 공통 틀(상단바, 탭 배지, 배너)
  - 팀 화면에 있는 동안 **30초마다**, 탭이 보일 때만 부릅니다.
  - 내 동작 직후에도 바로 부릅니다(T6).
- **권한**: 팀원
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | DB·계산 |
|---|---|:-:|---|---|
| team.teamId | long | ○ | | |
| team.name | string | ○ | | |
| team.memberCount | int | ○ | | |
| team.capacity | int | ○ | | |
| me.userId | long | ○ | | |
| me.displayName | string | ○ | | |
| me.role | string | ○ | `LEADER` / `MEMBER` | `team.leader_user_id` |
| leader | UserRef | NULL 가능 | 팀장이 없으면 null | `team.leader_user_id` |
| badges.inbox | int | NULL 가능 | 요청함 미처리 수. 팀장이 아니면 null | `assign_request` PENDING + `team_request` WAITING |
| badges.inboxLevel | string | NULL 가능 | 가장 급한 요청의 남은 시간 색 `RED` / `ORANGE` / `PURPLE` | 계산 |
| badges.votes | int | ○ | 내가 투표권자인데 아직 하지 않은 투표 수 | `vote_voter` - `ballot` |
| badges.votesLevel | string | NULL 가능 | 위와 같음 | |
| banners | array | ○ | 보여 줄 배너. 급한 순서로(ui-spec 1-3) 정렬합니다. 2줄 자르기는 화면이 합니다 | |
| banners[].type | string | ○ | `OFFER` / `INBOX` / `VOTE` / `ELECTION` / `NO_LEADER` | |
| banners[].count | int | NULL 가능 | OFFER·INBOX·VOTE의 건수 | |
| banners[].deadline | string(시각) | NULL 가능 | 가장 급한 항목의 기한 | |
| banners[].electionPhase | string | NULL 가능 | ELECTION일 때 `APPLYING` / `NOMINATING` / `VOTING` | `leader_election.status` |
| serverTime | string(시각) | ○ | | |

```json
{
  "team": { "teamId": 1, "name": "캡스톤 디자인 3조", "memberCount": 5, "capacity": 6 },
  "me": { "userId": 2, "displayName": "이서준", "role": "MEMBER" },
  "leader": { "userId": 1, "displayName": "김민지", "left": false },
  "badges": { "inbox": null, "inboxLevel": null, "votes": 1, "votesLevel": "PURPLE" },
  "banners": [
    { "type": "OFFER", "count": 1, "deadline": "2026-12-23T01:42:00+09:00", "electionPhase": null },
    { "type": "VOTE", "count": 1, "deadline": "2026-12-23T12:00:00+09:00", "electionPhase": null }
  ],
  "serverTime": "2026-12-22T18:00:00+09:00"
}
```

- **색 기준**: `*Level`은 3시간 이하 RED, 6시간 이하 ORANGE, 그 밖에는 PURPLE입니다. 기준 시간 (AI 판단, 사용자 위임 2026-12-28).
- **실패**: 공통(0-3). 410을 받으면 화면은 B2로 가서 E4 문구를 보여 줍니다.

#### D-2. 홈 `GET /api/teams/{teamId}/home`
- **화면**: C1 (F9, F10)
- **권한**: 팀원
- **Query Parameter**

| 이름 | 자료형 | 필수 | 검증 | 설명 |
|---|---|:-:|---|---|
| others | string | | 쉼표로 구분한 userId 목록. 예: `others=1,5`. 모두 이 팀의 ACTIVE 팀원이어야 합니다 | ④ 다른 사람 업무 필터(F10). 비우면 전체 |

- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| empty | boolean | ○ | 팀에 업무가 하나도 없으면 true → "아직 업무가 없습니다" |
| offers | OfferRow[] | ○ | ① 받은 배정 제안. 없으면 `[]` → 영역을 숨깁니다 |
| mine | MyTaskRow[] | ○ | ② 내 업무 |
| unassigned | UnassignedRow[] | ○ | ③ 담당자 없는 업무 |
| others.totalCount | int | ○ | 필터를 적용한 ④ 전체 개수 |
| others.filtered | boolean | ○ | 필터 적용 중인지 |
| others.filterUsers | UserRef[] | ○ | 고른 사람(그룹 머리 "필터 적용 중 · 김민지 외 1명") |
| others.items | TaskRow[] | ○ | ④ 다른 사람 업무 전체. 10줄 자르기는 화면이 합니다 |
| serverTime | string(시각) | ○ | |

정렬
- 각 그룹은 마감일이 가까운 순입니다. 마감일이 없는 업무는 뒤로 가고, 같으면 등록 순입니다(`task.created_at`).
- ①은 응답 기한이 가까운 순입니다.

**OfferRow**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| offerId | long | ○ | | `assign_offer.id` |
| task | {taskId, title, due} | ○ | | |
| offeredBy | UserRef | ○ | 제안한 팀장 | `assign_offer.offered_by` |
| deadline | string(시각) | ○ | 응답 기한(24시간) | `assign_offer.expires_at` |

**MyTaskRow** = TaskRow + 아래 필드

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| myStatus | string | ○ | 내 담당자별 상태(동작 열의 선택 상자) | 내 `task_assignment.status` |
| autoAssigned | boolean | ○ | "자동 배정됨" 표시 | 내 배정의 `source='AUTO'` |
| can.refuse | boolean | ○ | [거부] 버튼 | 위와 같음 |

**UnassignedRow** = TaskRow + 아래 필드

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| myRequest | MyRequest | NULL 가능 | 내 담당 요청 상태 | `assign_request` |
| can.request | boolean | ○ | [담당 요청]: 팀장 외 팀원, 대기 중인 요청이 없을 때 | |
| can.cancelRequest | boolean | ○ | [요청 취소] | |
| can.selfAssign | boolean | ○ | [내가 맡기]: 팀장일 때 | |

**MyRequest** (홈과 업무 상세에서 같이 씀)

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| requestId | long | ○ | | `assign_request.id` |
| status | string | ○ | `PENDING`(요청 중) / `REJECTED`(거절됨) / `ESCALATED`(팀원 투표로 넘어감) | `assign_request.status` |
| rejectReason | string | NULL 가능 | 거절 사유(입력했을 때만) | `assign_request.reject_reason` |
| deadline | string(시각) | NULL 가능 | PENDING일 때 12시간 기한 | `assign_request.expires_at` |
| voteId | long | NULL 가능 | ESCALATED일 때 그 투표 | `vote.assign_request_id` |

- **거절 표시 기간** (사용자 결정 2026-12-23, Q2)
  - 그 업무에 대한 나의 **가장 최근** 요청이 REJECTED이면 보여 줍니다.
  - 다시 요청하거나 담당자가 되면 더 이상 보이지 않습니다.
- **다시 요청** (사용자 결정 2026-12-23, Q7): 거절된 뒤에도 `can.request`가 true입니다.

```json
{
  "empty": false,
  "offers": [
    { "offerId": 7, "task": { "taskId": 16, "title": "중간 발표 리허설 일정 잡기", "due": { "dueDate": "2026-12-26", "dueLabel": "D-4", "dueLevel": "NORMAL" } },
      "offeredBy": { "userId": 1, "displayName": "김민지", "left": false }, "deadline": "2026-12-23T01:42:00+09:00" }
  ],
  "mine": [
    { "taskId": 11, "title": "자료 조사 보고서", "status": "IN_PROGRESS", "unassigned": false,
      "due": { "dueDate": "2026-12-24", "dueLabel": "D-2", "dueLevel": "WARN" },
      "assignees": [
        { "user": { "userId": 2, "displayName": "이서준", "left": false }, "status": "IN_PROGRESS", "autoAssigned": false },
        { "user": { "userId": 3, "displayName": "박하은", "left": false }, "status": "TODO", "autoAssigned": false } ],
      "createdBy": { "userId": 1, "displayName": "김민지", "left": false },
      "myStatus": "IN_PROGRESS", "autoAssigned": false, "can": { "refuse": false } }
  ],
  "unassigned": [
    { "taskId": 14, "title": "참고 문헌 정리", "status": "TODO", "unassigned": true,
      "due": { "dueDate": "2026-12-29", "dueLabel": "D-7", "dueLevel": "NORMAL" }, "assignees": [],
      "createdBy": { "userId": 4, "displayName": "최도윤", "left": false },
      "myRequest": { "requestId": 21, "status": "PENDING", "rejectReason": null, "deadline": "2026-12-23T06:00:00+09:00", "voteId": null },
      "can": { "request": false, "cancelRequest": true, "selfAssign": false } }
  ],
  "others": { "totalCount": 12, "filtered": false, "filterUsers": [], "items": [] },
  "serverTime": "2026-12-22T18:00:00+09:00"
}
```

- **실패**: 400 `VALIDATION_FAILED`(`others`에 팀원이 아닌 ID, field `others`)

#### D-3. 대시보드 `GET /api/teams/{teamId}/dashboard`
- **화면**: C5 (F11)
- **권한**: 팀원
- **Query Parameter**: `member` long (선택). 한 명을 고르면 요약·팀원별 현황·마감 임박·지연이 그 사람이 담당한 업무 기준이 됩니다.
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | 계산 기준 (erd C1·C2) |
|---|---|:-:|---|---|
| filterMember | UserRef | NULL 가능 | | |
| summary.trackedTaskCount | int | ○ | 진행 중인 업무 수(임시 목록 제외) | `deleted_at IS NULL AND unassigned=FALSE` |
| summary.doneTaskCount | int | ○ | 그중 완료 | `task.status='DONE'` |
| summary.progressRate | int | NULL 가능 | 진행률 % (소수점 버림). trackedTaskCount가 0이면 null → "아직 진행 중인 업무가 없습니다" | done ÷ tracked × 100 |
| summary.inProgressCount | int | ○ | 상태가 '진행 중'인 업무 수 | `task.status='IN_PROGRESS'` |
| summary.dueSoonCount | int | ○ | 마감 임박(D-3 이내, 미완료) | KstClock |
| summary.dueSoonLevel | string | ○ | D-1 이내가 있으면 `DANGER`, 아니면 `WARN`. 0건이면 `NONE` | |
| summary.overdueCount | int | ○ | 지연(마감이 지난 미완료) | |
| members | array | ○ | 팀원별 현황. ACTIVE 팀원 전원, 이름순 | 진행 중인 `task_assignment` |
| members[].user | UserRef | ○ | | |
| members[].assignedCount | int | ○ | 담당 수 | |
| members[].inProgressCount | int | ○ | 담당자별 상태가 진행 중 | |
| members[].doneCount | int | ○ | 담당자별 상태가 완료 | |
| dueSoon | TaskRow[] | ○ | 마감 임박 목록(마감일 순) | |
| overdue | TaskRow[] | ○ | 지연 목록(오래된 순) | |
| serverTime | string(시각) | ○ | | |

- 마감일이 없는 업무는 dueSoon·overdue에 들어가지 않습니다(F11).
- **실패**: 400 `VALIDATION_FAILED`(`member`가 팀원이 아님)

#### D-4. 칸반 `[선택]` `GET /api/teams/{teamId}/kanban`
- **화면**: C9 (N1)
- **권한**: 팀원
- **Query Parameter**: `members` string (선택, 쉼표 구분 userId 목록. D-2 `others`와 같은 검증)
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| columns.TODO | TaskRow[] | ○ | 업무 전체 상태 기준. 임시 목록 업무는 넣지 않습니다 |
| columns.IN_PROGRESS | TaskRow[] | ○ | |
| columns.DONE | TaskRow[] | ○ | |
| serverTime | string(시각) | ○ | |

- 카드에서 상태를 바꾸는 것은 F-7을 씁니다.

#### D-5. 활동 기록 `GET /api/teams/{teamId}/activity`
- **화면**: C7 (F12, F18)
- **권한**: 팀원 (활동 기록 열람은 추천안, features 0-1)
- **Query Parameter**

| 이름 | 자료형 | 필수 | 기본값 | 검증 |
|---|---|:-:|---|---|
| cursor | long | | 없음(최신부터) | 직전 응답의 `nextCursor` |
| size | int | | 50 | 1~100 |
| category | string | | 전체 | `TASK` / `TEAM` |

- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| items | array | ○ | 최신순(`created_at DESC, id DESC`) | `activity_log` |
| items[].logId | long | ○ | | `id` |
| items[].createdAt | string(시각) | ○ | | `created_at` |
| items[].category | string | ○ | `TASK` 업무 진행 / `TEAM` 팀 운영 | `category` |
| items[].eventType | string | ○ | erd E1 표의 값 | `event_type` |
| items[].actor | UserRef | NULL 가능 | 행동한 사람. 예약 작업이면 null(화면은 "자동 처리") | `actor_user_id` |
| items[].onBehalfOf | UserRef | NULL 가능 | 팀장이 대신 바꾼 경우의 원래 담당자 → "팀장 OOO가 대신 변경" | `on_behalf_of_user_id` |
| items[].task | object | NULL 가능 | `{taskId, title, deleted}`. 삭제된 업무는 `deleted=true`라 링크를 걸지 않습니다. title은 기록할 때의 제목 | `task_id`, `task_title`, `task.deleted_at` |
| items[].target | UserRef | NULL 가능 | 대상자(참여·탈퇴·내보내진 사람, 새 팀장) | `target_user_id` |
| items[].vote | object | NULL 가능 | `{voteId, type}` | `vote_id` |
| items[].detail | object | NULL 가능 | 이벤트별 추가 내용. 예: STATUS_CHANGED `{"from":"IN_PROGRESS","to":"DONE"}`, VOTE_RESULT `{"result":"PASSED","yes":3,"no":1}`, MEMBER_LEFT `{"autoAssigned":2}` | `detail` |
| nextCursor | long | NULL 가능 | 더 없으면 null → [더 보기] 숨김 | 마지막 항목의 `id` |
| serverTime | string(시각) | ○ | | |

```json
{
  "items": [
    { "logId": 305, "createdAt": "2026-12-22T17:40:00+09:00", "category": "TASK", "eventType": "STATUS_CHANGED",
      "actor": { "userId": 1, "displayName": "김민지", "left": false }, "onBehalfOf": { "userId": 4, "displayName": "최도윤", "left": false },
      "task": { "taskId": 12, "title": "설문 문항 정리", "deleted": false }, "target": null, "vote": null,
      "detail": { "from": "TODO", "to": "IN_PROGRESS" } }
  ],
  "nextCursor": 305,
  "serverTime": "2026-12-22T18:00:00+09:00"
}
```

- 기록하지 않는 사건(업무 수정·삭제, 담당 요청·승인·거절·취소, 자기 지정)은 이 목록에 없습니다(erd E1).
- **실패**: 400 `VALIDATION_FAILED`(size 범위)

#### D-6. 팀 화면 `GET /api/teams/{teamId}`
- **화면**: C8 (팀원·초대·팀 운영). 확인 창의 "영향 미리 보기" 숫자(ui-spec 1-3)도 여기서 받습니다.
- **권한**: 팀원. 일부 필드는 역할에 따라 null입니다.
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | DB·계산 |
|---|---|:-:|---|---|
| team | {teamId, name, memberCount, capacity, taskCount} | ○ | taskCount = 삭제되지 않은 업무 수(팀 삭제 미리 보기) | |
| me | {userId, role} | ○ | | |
| leader | UserRef | NULL 가능 | | |
| members | array | ○ | ACTIVE 팀원. 팀장 먼저, 그다음 참여 순 | `team_member` |
| members[].user | UserRef | ○ | | |
| members[].role | string | ○ | `LEADER` / `MEMBER` | |
| members[].joinedAt | string(시각) | ○ | | `team_member.joined_at` |
| members[].openTaskCount | int | ○ | 완료하지 않은 담당 건수(내보내기 미리 보기 "업무 N건") | 업무량 계산(erd C2) |
| members[].kickVote | object | NULL 가능 | 이 사람을 내보내는 투표가 진행 중이면 `{voteId, deadline}` → "내보내기 투표 진행 중" | `team_request` VOTING |
| members[].myKickRequest | object | NULL 가능 | 내가 보낸 접수 대기 요청 `{requestId, deadline}` → "내가 보낸 내보내기 요청 · 접수 대기" + [요청 취소] | `team_request` WAITING, requester=나 |
| members[].can.kickRequest | boolean | ○ | [내보내기 요청]. 본인·팀장이 아니고, 진행 중인 요청·투표가 없을 때 | |
| members[].blockedReason | string | NULL 가능 | `VOTE_IN_PROGRESS` 등 | |
| deleteRequest | object | NULL 가능 | 진행 중인 팀 삭제 요청·투표 `{requestId, status: WAITING/VOTING, mine, voteId, deadline}` | `team_request` DELETE_TEAM |
| leaderKick | object | NULL 가능 | **팀장 외 팀원에게만** 줍니다. 팀장에게는 null (사용자 결정 2026-12-23, Q10) | `leader_kick_request` |
| leaderKick.requestedByMe | boolean | ○ | 내가 요청했는지 → "요청함" + [요청 취소] | |
| leaderKick.requestCount | int | ○ | 현재 요청 수. 누가 요청했는지는 주지 않습니다 | ACTIVE 행 수 |
| leaderKick.requiredCount | int | ○ | 과반 기준 = floor(팀장을 뺀 팀원 수 ÷ 2) + 1 | |
| leaderKick.deadline | string(시각) | NULL 가능 | 첫 요청 + 24시간. 요청이 0이면 null | |
| leaderKick.available | boolean | ○ | 팀장이 있어야 요청할 수 있습니다 | |
| election | object | NULL 가능 | 진행 중인 팀장 교체 `{electionId, phase, applyDeadline}` → "교체 진행 중" + [투표 보기] | `leader_election` |
| can.startElection | boolean | ○ | 팀장이고 진행 중인 교체가 없을 때 | |
| can.deleteTeam | boolean | ○ | 진행 중인 팀 삭제 요청·투표가 없을 때 | |
| soleMember | boolean | ○ | 팀장 혼자 남음 → 확인 창 "팀이 바로 삭제됩니다" | |
| can.leave | boolean | ○ | 팀장이면 false | |
| leaveBlockedReason | string | NULL 가능 | 팀장이면 `LEADER_CANNOT_LEAVE` | |
| serverTime | string(시각) | ○ | | |

```json
{
  "team": { "teamId": 1, "name": "캡스톤 디자인 3조", "memberCount": 5, "capacity": 6, "taskCount": 18 },
  "me": { "userId": 2, "role": "MEMBER" },
  "leader": { "userId": 1, "displayName": "김민지", "left": false },
  "members": [
    { "user": { "userId": 5, "displayName": "정유나", "left": false }, "role": "MEMBER", "joinedAt": "2026-12-01T10:00:00+09:00",
      "openTaskCount": 2, "kickVote": { "voteId": 31, "deadline": "2026-12-23T12:00:00+09:00" }, "myKickRequest": null,
      "can": { "kickRequest": false }, "blockedReason": "VOTE_IN_PROGRESS" }
  ],
  "deleteRequest": null,
  "leaderKick": { "requestedByMe": true, "requestCount": 1, "requiredCount": 3, "deadline": "2026-12-23T14:10:00+09:00", "available": true },
  "election": null,
  "can": { "startElection": false, "deleteTeam": true, "leave": true },
  "soleMember": false,
  "leaveBlockedReason": null,
  "serverTime": "2026-12-22T18:00:00+09:00"
}
```

---

### E. 업무

#### E-1. 업무 등록 `POST /api/teams/{teamId}/tasks`
- **화면**: C3 등록 모드 (F6-1)
  - 열리는 곳: 홈·대시보드·칸반의 [+ 업무], C1 ③ "+ 업무 추가"
- **권한**: 팀원. `offerUserIds`는 팀장만 보낼 수 있습니다.
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| title | string | ○ | 1~100자 | `task.title` |
| description | string | | 2,000자까지 | `task.description` |
| dueDate | string(날짜) | | 오늘(KST) 이후 | `task.due_date` |
| offerUserIds | long[] | | 팀장만. 0명 이상, **여러 명 가능** (사용자 결정 2026-12-23, Q4). 중복은 하나로 합칩니다. 각 ID는 팀장 본인이 아닌 ACTIVE 팀원이어야 합니다 | `assign_offer` 사람마다 1행 |

- **Response 201**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| task | TaskRow | ○ | 새 업무. `unassigned=true`, `status=TODO` |
| offers | array | ○ | 보낸 제안 `[{offerId, user: UserRef, deadline}]`. 없으면 `[]` |

```json
// 요청 (팀장 김민지)
{ "title": "중간 발표 리허설 일정 잡기", "description": null, "dueDate": "2026-12-26", "offerUserIds": [2] }
// 201
{ "task": { "taskId": 16, "title": "중간 발표 리허설 일정 잡기", "status": "TODO", "unassigned": true,
            "due": { "dueDate": "2026-12-26", "dueLabel": "D-4", "dueLevel": "NORMAL" }, "assignees": [],
            "createdBy": { "userId": 1, "displayName": "김민지", "left": false } },
  "offers": [ { "offerId": 7, "user": { "userId": 2, "displayName": "이서준", "left": false }, "deadline": "2026-12-23T18:00:00+09:00" } ] }
```

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 제목 누락·길이, 과거 마감일, `offerUserIds`에 팀원이 아닌 사람(`NOT_A_TEAM_MEMBER`)이나 본인(`NOT_ALLOWED_TARGET`) |
| 403 | `FORBIDDEN` | 팀원이 `offerUserIds`를 보냄 |

- **처리**
  - 한 트랜잭션에서 `task`, `activity_log`(TASK_CREATED), `assign_offer`(사람마다, +24시간)를 만듭니다.
  - 하나라도 실패하면 전체를 취소합니다.

#### E-2. 업무 상세 `GET /api/teams/{teamId}/tasks/{taskId}`
- **화면**: C2 오른쪽 패널. 진입하는 곳: C1, C4, C5, C6, C7, C9
- **권한**: 팀원
- **Path Variable**: `teamId` long ○, `taskId` long ○
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| taskId, title, status, unassigned, due, createdBy | | ○ | TaskRow와 같음 | |
| description | string | NULL 가능 | | `task.description` |
| createdAt | string(시각) | ○ | | `task.created_at` |
| version | int | ○ | 수정할 때 그대로 돌려보냅니다(E-3) | `task.version` |
| assignees | array | ○ | AssigneeRef + 아래 필드 | `task_assignment` |
| assignees[].assignedAt | string(시각) | ○ | | `assigned_at` |
| assignees[].can.changeStatus | boolean | ○ | 본인이거나 내가 팀장 | |
| assignees[].can.remove | boolean | ○ | 내가 팀장 → [빼기] | |
| pendingOffers | array | NULL 가능 | **팀장에게만** 줍니다. 대기 중인 제안 `[{offerId, user, deadline}]` | `assign_offer` PENDING |
| myOffer | object | NULL 가능 | 내가 받은 대기 중 제안 `{offerId, deadline}` → [수락][거절] | |
| myRequest | MyRequest | NULL 가능 | D-2와 같음 | |
| linkedPendingCount | int | ○ | 삭제 미리 보기 "담당 요청·배정 제안 N건이 함께 취소됩니다" | PENDING인 요청 + 제안 수 |
| offerableUsers | UserRef[] | NULL 가능 | 팀장에게만. 제안을 보낼 수 있는 팀원(담당자, 대기 중인 제안 대상은 뺌, ui-spec C2) | |
| can.edit | boolean | ○ | 팀장, 등록자, 담당자 | |
| can.delete | boolean | ○ | 팀장, 등록자 | |
| can.request | boolean | ○ | 팀장 외 팀원 중 담당자가 아니고 대기 중인 요청이 없는 사람 | |
| can.cancelRequest | boolean | ○ | | |
| can.selfAssign | boolean | ○ | 팀장이고 담당자가 아님 | |
| can.offer | boolean | ○ | 팀장 | |
| can.refuse | boolean | ○ | 내가 자동 배정으로 받은 담당자 | |
| serverTime | string(시각) | ○ | | |

- **실패**
  - 404 `NOT_FOUND`: 없는 업무
  - 409 `TASK_DELETED`: 삭제된 업무 → E6 "삭제된 업무입니다"

#### E-3. 업무 수정 `PATCH /api/teams/{teamId}/tasks/{taskId}`
- **화면**: C3 수정 모드 (F6-2)
- **권한**: 팀장, 등록자, 지금 담당자. 완료된 업무도 고칠 수 있습니다.
- **Request Body**: 보낸 필드만 바꿉니다. 설명과 마감일을 지우려면 `null`을 보냅니다.

| 필드 | 자료형 | 필수 | 검증 |
|---|---|:-:|---|
| title | string | | 1~100자 |
| description | string 또는 null | | 2,000자까지 |
| dueDate | string(날짜) 또는 null | | 값을 **바꿀 때만** 오늘 이후인지 검사합니다. 이미 지난 마감일을 그대로 두는 것은 됩니다 |
| version | int | ○ | E-2에서 받은 값 |

- **Response 200**: E-2와 같은 모양(새 `version`)
- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 입력 오류 |
| 403 | `FORBIDDEN` | 권한 없음(수정 중에 담당자에서 빠진 경우 포함) |
| 409 | `VERSION_CONFLICT` | 다른 사람이 먼저 고침 → 최신 내용을 다시 불러옴 |
| 409 | `TASK_DELETED` | |

- **처리**: 활동 기록을 남기지 않습니다(F6-2).

#### E-4. 업무 삭제 `DELETE /api/teams/{teamId}/tasks/{taskId}`
- **화면**: C2 [삭제] → 확인 창
- **권한**: 팀장, 등록자
- **Response 200**: `{ "cancelledCount": 2 }` — 함께 취소한 담당 요청과 배정 제안 수
- **실패**: 403 `FORBIDDEN`, 409 `TASK_DELETED`
- **처리**
  - `task.deleted_at`을 채웁니다.
  - 대기 중인 `assign_request`와 `assign_offer`를 CANCELLED로 바꿉니다.
  - 이 업무의 요청으로 생긴 진행 중인 투표(ASSIGN_REQUEST)는 결과 없이 CLOSED로 닫습니다.
  - 활동 기록을 남기지 않습니다(F6-3).

#### E-5. 담당자 빼기 `DELETE /api/teams/{teamId}/tasks/{taskId}/assignees/{userId}`
- **화면**: C2 담당자 옆 [빼기] → 확인 창 (F6-4)
- **권한**: 팀장(추천안)
- **Path Variable**: `userId` long ○. 지금 담당 중인 사람이어야 합니다.
- **Response 200**: `{ "taskStatus": "TODO", "unassigned": true }`
  - 담당자가 0명이 되면 `unassigned=true`가 되어 '담당자 없는 업무'로 돌아갑니다.
- **실패**
  - 403 `FORBIDDEN`
  - 404 `NOT_FOUND`: 그 사람이 담당자가 아님
  - 409 `TASK_DELETED`
- **처리**: 배정을 `ended_at`, `end_reason='REMOVED'`로 끝내고 업무 상태를 다시 계산합니다(`TaskStatusCalculator`).

#### E-6. 배정 제안 보내기 `POST /api/teams/{teamId}/tasks/{taskId}/offers`
- **화면**: C2 [배정 제안] + 팀원 선택 (F6-5)
- **권한**: 팀장
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 |
|---|---|:-:|---|
| userIds | long[] | ○ | 1명 이상, **여러 명 가능**(Q4). 팀장 본인이 아닌 ACTIVE 팀원 |

- **Response 201**: `{ "offers": [ { "offerId": 8, "user": UserRef, "deadline": "..." } ] }`
- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 빈 목록, 팀원이 아님, 본인 |
| 403 | `FORBIDDEN` | 팀장이 아님 |
| 409 | `ALREADY_ASSIGNEE` | 그중 누가 이미 담당자. 해당 ID는 본문 `details.userIds`에 |
| 409 | `DUPLICATE_PENDING` | 그중 누구에게 같은 업무의 제안이 대기 중(`status=PENDING`. 24시간이 지났어도 아직 처리되지 않았으면 포함) |
| 409 | `TASK_DELETED` | |

- **처리**
  - 전부 성공하거나 전부 실패합니다.
  - **대기 중의 기준** (사용자 결정 2026-12-29): 중복 검사, E-2의 `pendingOffers`·`offerableUsers`·`linkedPendingCount`, E-4의 함께 취소는 기한과 관계없이 `status=PENDING`으로 판단합니다(DB의 "대기 중 1개" 제약과 같은 기준). 받은 사람의 수락·거절(E-7·E-8)과 `myOffer`·홈 ①은 24시간 안일 때만입니다.
  - 제안마다 기한은 24시간입니다. 지나면 받은 사람이 퇴출됩니다(F6-5, 예약 작업).

#### E-7. 배정 제안 수락 `POST /api/teams/{teamId}/offers/{offerId}/accept`
- **화면**: C1 ① [수락], C2 (F6-5)
- **권한**: 제안을 받은 본인
- **Response 200**: `{ "taskId": 16, "myStatus": "TODO" }`. 화면은 그 행을 ② 내 업무로 옮깁니다.
- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 403 | `FORBIDDEN` | 본인이 받은 제안이 아님 |
| 409 | `EXPIRED` | 24시간이 지남. 이미 퇴출됐다면 보통 410을 먼저 받습니다 |
| 409 | `ALREADY_HANDLED` | 이미 수락·거절·취소됨 |
| 409 | `ALREADY_ASSIGNEE` | 그 사이 다른 방법으로 담당자가 됨 |
| 409 | `TASK_DELETED` | |

- **처리**: `assign_offer`를 ACCEPTED로 바꾸고, `task_assignment(source='OFFER')`를 추가하고, 업무 상태를 다시 계산합니다.

#### E-8. 배정 제안 거절 `POST /api/teams/{teamId}/offers/{offerId}/reject`
- **화면**: C1 ① [거절], C2
- **권한**: 제안을 받은 본인
- **Request Body**: 없음
- **Response 204**: 업무는 그대로입니다.
- **실패**: E-7과 같습니다(`ALREADY_ASSIGNEE` 제외).

---

### F. 담당

#### F-1. 담당 요청 `POST /api/teams/{teamId}/tasks/{taskId}/assign-requests`
- **화면**: C1 ③ [담당 요청], C2 [담당 요청] (F7-1). 담당자가 있는 업무에도 공동 담당을 요청할 수 있습니다.
- **권한**: 팀장 외 팀원(0-1)
- **Request Body**: 없음
- **Response 201**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| myRequest | MyRequest | ○ | `status=PENDING`, `deadline`=+12시간. 팀장이 없으면 바로 `ESCALATED`와 `voteId` |

- **팀장이 없는 동안** (사용자 결정 2026-12-23, Q15)
  - 요청을 만들자마자 팀원 찬반 투표(24시간)를 시작합니다.
  - 투표권자는 ACTIVE 팀원 전원입니다. 팀장이 없으므로 '팀장을 뺀 전원'과 같습니다.
  - 잠수 횟수(F17-2)에는 세지 않습니다.
- **다시 요청** (사용자 결정 2026-12-23, Q7): 거절 이력은 검사하지 않습니다.
- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 403 | `FORBIDDEN` | 팀장이 요청함(팀장은 F-6 [내가 맡기]) |
| 409 | `ALREADY_ASSIGNEE` | 이미 담당자 |
| 409 | `DUPLICATE_PENDING` | 같은 업무에 이미 요청 중(`status=PENDING`. 12시간이 지났어도 아직 투표로 넘어가지 않았으면 포함) |
| 409 | `TASK_DELETED` | |

- **처리**: 활동 기록을 남기지 않습니다(F7-3).
- **대기 중의 기준** (사용자 결정 2026-12-29): 다시 요청(이 API), 요청 취소(F-2), D-2·E-2의 `can.request`·`can.cancelRequest`, E-2 `linkedPendingCount`, E-4의 함께 취소는 기한과 관계없이 `status=PENDING`으로 판단합니다. 팀장의 승인·거절(F-4·F-5)과 요청함(F-3)은 12시간 안일 때만입니다(F17-1).

#### F-2. 담당 요청 취소 `DELETE /api/teams/{teamId}/assign-requests/{requestId}`
- **화면**: C1 ③ [요청 취소], C2 (사용자 결정 2026-12-22)
- **권한**: 요청한 본인
- **Response 204**
- **실패**
  - 403 `FORBIDDEN`
  - 409 `ALREADY_HANDLED`: 이미 승인·거절됨, 또는 12시간이 지나 투표로 넘어감(`ESCALATED`)
  - 투표 단계(L8) 전에는 12시간이 지나도 `PENDING`으로 남으므로 취소할 수 있습니다 (사용자 결정 2026-12-29)
- **처리**: `status='CANCELLED'`로 바꿉니다. 팀장 요청함 배지에서도 빠집니다.

#### F-3. 요청함 `GET /api/teams/{teamId}/inbox`
- **화면**: C4 (F7-2)
- **권한**: 팀장. 팀원이 부르면 403 → E2 "팀장만 이용할 수 있는 화면입니다."
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| items | array | ○ | 남은 시간이 적은 순 | |
| items[].kind | string | ○ | `ASSIGN_REQUEST`(담당 요청) / `DELETE_TEAM`(팀 삭제 요청) / `KICK_MEMBER`(팀원 내보내기 요청) | `assign_request` / `team_request.type` |
| items[].requestId | long | ○ | kind에 따라 `assign_request.id` 또는 `team_request.id` | |
| items[].task | {taskId, title} | NULL 가능 | ASSIGN_REQUEST일 때 | |
| items[].target | UserRef | NULL 가능 | KICK_MEMBER일 때 | `team_request.target_user_id` |
| items[].requester | UserRef | ○ | | `requester_id` |
| items[].requestedAt | string(시각) | ○ | | `requested_at` |
| items[].deadline | string(시각) | ○ | 12시간 기한 | `expires_at` |
| items[].openTaskCount | int | NULL 가능 | KICK_MEMBER 대상의 미완료 업무 수 | |
| serverTime | string(시각) | ○ | | |

```json
{
  "items": [
    { "kind": "ASSIGN_REQUEST", "requestId": 20, "task": { "taskId": 14, "title": "참고 문헌 정리" }, "target": null,
      "requester": { "userId": 3, "displayName": "박하은", "left": false },
      "requestedAt": "2026-12-22T09:10:00+09:00", "deadline": "2026-12-22T21:10:00+09:00", "openTaskCount": null },
    { "kind": "KICK_MEMBER", "requestId": 9, "task": null, "target": { "userId": 3, "displayName": "박하은", "left": false },
      "requester": { "userId": 2, "displayName": "이서준", "left": false },
      "requestedAt": "2026-12-22T12:00:00+09:00", "deadline": "2026-12-23T00:00:00+09:00", "openTaskCount": 3 }
  ],
  "serverTime": "2026-12-22T18:00:00+09:00"
}
```

- **처리 버튼**
  - ASSIGN_REQUEST → F-4, F-5
  - DELETE_TEAM·KICK_MEMBER → G-3(거부 버튼 없음)

#### F-4. 담당 요청 승인 `POST /api/teams/{teamId}/assign-requests/{requestId}/approve`
- **화면**: C4 [승인] (F7-3)
- **권한**: 팀장
- **Request Body**: 없음
- **Response 200**: `{ "taskId": 14, "assignee": AssigneeRef }`
- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 403 | `FORBIDDEN` | 팀장이 아님 |
| 409 | `ALREADY_HANDLED` | 이미 처리됨, 요청자가 취소함, 12시간이 지나 투표로 넘어감 |
| 409 | `TASK_DELETED` | 업무 삭제됨 |
| 409 | `REQUESTER_LEFT` | 요청자가 탈퇴함 |
| 409 | `ALREADY_ASSIGNEE` | 요청자가 그 사이 다른 방법으로 담당자가 됨 |

- **처리**
  - `assign_request`를 APPROVED로 바꾸고 `handled_by`, `handled_at`을 채웁니다.
  - `task_assignment(source='APPROVED')`를 추가하고 업무 상태를 다시 계산합니다.
  - 열린 팀장 잠수 기록이 있으면 닫습니다(erd D9).

#### F-5. 담당 요청 거절 `POST /api/teams/{teamId}/assign-requests/{requestId}/reject`
- **화면**: C4 [거절] → 사유 입력 창 → [거절하기]
- **권한**: 팀장
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| rejectReason | string | | 직접 입력, 200자까지. 비우면 null (사용자 결정 2026-12-23, Q2) | `assign_request.reject_reason` |

- **Response 204**
- **실패**: F-4와 같고(`ALREADY_ASSIGNEE` 제외), 200자를 넘으면 400 `VALIDATION_FAILED`
- **처리**
  - 요청자의 홈과 업무 상세에 "거절됨 · 사유"가 보입니다. 다시 요청하거나 담당자가 되기 전까지입니다(Q2).
  - 팀장 잠수 기록을 닫습니다.

#### F-6. 팀장의 자기 지정 `POST /api/teams/{teamId}/tasks/{taskId}/self-assign`
- **화면**: C1 ③ [내가 맡기], C2 (F7-4, 사용자 결정 2026-12-22)
- **권한**: 팀장
- **Request Body**: 없음
- **Response 200**: `{ "taskId": 15, "myStatus": "TODO", "unassigned": false }`
- **실패**
  - 403 `FORBIDDEN`
  - 409 `ALREADY_ASSIGNEE`, `TASK_DELETED`
- **처리**
  - `task_assignment(source='SELF')`를 추가하고 업무 상태를 다시 계산합니다.
  - 활동 기록에 남기지 않습니다(Q13 AI 판단, 사용자 위임 2026-12-28).
  - 잠수 판정에서 '팀장이 다시 활동한 것'으로 봅니다(Q14 AI 판단, 사용자 위임 2026-12-28).

#### F-7. 담당자별 상태 변경 `PATCH /api/teams/{teamId}/tasks/{taskId}/assignees/{userId}/status`
- **화면**: C1 ② 상태 선택, C2 담당자별 상태, C9 카드 (F8)
- **권한**: `userId`가 나 자신(본인 담당 건), 또는 내가 팀장(대신 변경)
- **Path Variable**: `userId` long ○. 지금 그 업무를 담당 중인 사람
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| status | string | ○ | `TODO` / `IN_PROGRESS` / `DONE`. 완료에서 되돌릴 수 있습니다(추천안) | `task_assignment.status` |

- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| assignee | AssigneeRef | ○ | 바뀐 담당자 |
| taskStatus | string | ○ | 다시 계산한 업무 전체 상태 |

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 잘못된 상태 값 |
| 403 | `FORBIDDEN` | 팀원이 남의 담당 건을 바꿈 |
| 404 | `NOT_FOUND` | 그 사람이 담당자가 아님(그 사이 빠짐) |
| 409 | `TASK_DELETED` | |

- **처리**
  - 같은 값이면 아무것도 바꾸지 않고 200을 줍니다. 기록도 없습니다.
  - 바뀌면 `status_changed_at`을 채우고, 업무 상태를 다시 계산하고, `activity_log`(STATUS_CHANGED, `detail.from/to`)를 남깁니다.
  - 팀장이 대신 바꾸면 기록의 `actor`는 팀장, `onBehalfOf`는 담당자입니다.

#### F-8. 자동 배정 거부 `POST /api/teams/{teamId}/tasks/{taskId}/assignees/me/refuse`
- **화면**: C1 ② [거부], C2 [거부] → 확인 창 (F15-3)
- **권한**: 그 업무를 자동 배정(`source='AUTO'`)으로 받아 지금 담당 중인 본인
- **Request Body**: 없음
- **Response 200**: `{ "taskStatus": "TODO", "unassigned": true }`
- **실패**
  - 403 `FORBIDDEN`: 자동 배정 건이 아님
  - 404 `NOT_FOUND`: 담당자가 아님
  - 409 `TASK_DELETED`
- **처리**: `ended_at`과 `end_reason='REFUSED'`를 채우고, 업무 상태를 다시 계산하고, `activity_log`(AUTO_ASSIGN_REFUSED)를 남깁니다.

---

### G. 팀 운영

#### G-1. 팀 삭제·팀원 내보내기 요청 `POST /api/teams/{teamId}/team-requests`
- **화면**: C8 ① [내보내기 요청], C8 ⑤ [팀 삭제 요청] → 확인 창 (F14-1, F14-2)
- **권한**: 팀원(팀장 포함)
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| type | string | ○ | `DELETE_TEAM` / `KICK_MEMBER` | `team_request.type` |
| targetUserId | long | KICK_MEMBER면 ○ | ACTIVE 팀원이고 팀장도 본인도 아님. DELETE_TEAM이면 보내지 않음 | `team_request.target_user_id` |

- **Response 201** (요청이 만들어짐)

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| requestId | long | ○ | |
| status | string | ○ | `WAITING`(팀원이 요청, 접수 대기) / `VOTING`(팀장이 요청했거나 팀장이 없음) |
| deadline | string(시각) | NULL 가능 | WAITING이면 자동 접수까지의 12시간 기한 |
| voteId | long | NULL 가능 | VOTING이면 만든 투표 |

- **Response 200**: 혼자 남은 팀장의 팀 삭제(F14-1)
  - 본문: `{ "deleted": true }`
  - 투표 없이 바로 삭제하고, 화면은 B2로 갑니다.
- **팀장이 없는 동안** (사용자 결정 2026-12-23, Q15): 팀원이 요청해도 바로 VOTING으로 만듭니다.

```json
// 요청 (팀원 이서준)
{ "type": "KICK_MEMBER", "targetUserId": 3 }
// 201
{ "requestId": 9, "status": "WAITING", "deadline": "2026-12-23T00:00:00+09:00", "voteId": null }
```

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | type 오류, KICK_MEMBER인데 targetUserId 없음, 대상이 팀장·본인(`NOT_ALLOWED_TARGET`), 대상이 팀원 아님 |
| 409 | `VOTE_IN_PROGRESS` | 같은 대상의 요청이나 투표가 진행 중(팀 삭제는 팀 단위) |
| 409 | `TARGET_LEFT` | 대상이 그 사이 나감 |

- **처리**: VOTING이면 `vote`와 `vote_voter`를 만듭니다(erd D4).
  - 팀 삭제: 투표권자는 전원입니다.
  - 팀원 내보내기: 대상자를 뺀 전원입니다.

#### G-2. 요청 취소 `DELETE /api/teams/{teamId}/team-requests/{requestId}`
- **화면**: C8 ① 행의 [요청 취소], C8 ⑤ [요청 취소] (사용자 결정 2026-12-22)
- **권한**: 요청한 본인, 접수 대기(WAITING)일 때만
- **Response 204**
- **실패**
  - 403 `FORBIDDEN`
  - 409 `ALREADY_HANDLED`: 이미 투표가 시작됨

#### G-3. 요청 접수 (투표 시작) `POST /api/teams/{teamId}/team-requests/{requestId}/accept`
- **화면**: C4 [접수하고 투표 시작]
- **권한**: 팀장. 거부 API는 없습니다.
- **Response 200**: `{ "voteId": 32, "deadline": "2026-12-23T18:00:00+09:00" }`
- **실패**
  - 403 `FORBIDDEN`
  - 409 `ALREADY_HANDLED`: 취소됐거나 이미 자동 접수됨
  - 409 `TARGET_LEFT`
- **처리**
  - `status='VOTING'`으로 바꾸고 `accepted_at`, `accepted_by`를 채웁니다.
  - `vote`(최대 24시간)를 만듭니다.
  - 팀장 잠수 기록을 닫습니다.

#### G-4. 팀장 내보내기 요청 `POST /api/teams/{teamId}/leader-kick`
- **화면**: C8 ③ [팀장 내보내기 요청] → 확인 창 (F14-3)
- **권한**: 팀장 외 팀원. 팀장이 있어야 합니다.
- **Request Body**: 없음
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| executed | boolean | ○ | 이 요청으로 과반수에 이르러 바로 실행됐는지 |
| requestCount | int | ○ | 실행됐으면 실행 시점의 수 |
| requiredCount | int | ○ | 과반 기준 |
| deadline | string(시각) | NULL 가능 | 첫 요청 + 24시간 |
| electionId | long | NULL 가능 | 실행됐으면 자동으로 시작한 팀장 교체 |

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 403 | `FORBIDDEN` | 팀장이 요청함 |
| 409 | `DUPLICATE_PENDING` | 이미 요청함 |
| 409 | `ALREADY_HANDLED` | 팀장이 없음(이미 실행됨) |

- **처리**: 과반수가 되면 한 트랜잭션에서 실행합니다(erd D2).
  - 팀장을 KICKED로 바꾸고 `leader_user_id`를 NULL로 합니다. 다시 참여는 할 수 있습니다(사용자 결정 2026-12-23).
  - 팀장의 미완료 업무를 자동 배정합니다.
  - 활동 기록(LEADER_KICKED)을 남깁니다.
  - 팀장 교체를 시작합니다.
  - 그 순간 대기 중이던 담당 요청과 팀 요청은 바로 투표로 넘깁니다(Q15).

#### G-5. 팀장 내보내기 요청 취소 `DELETE /api/teams/{teamId}/leader-kick`
- **화면**: C8 ③ [요청 취소] (사용자 결정 2026-12-22)
- **권한**: 요청한 본인, 과반수에 이르기 전까지
- **Response 204**
- **실패**
  - 404 `NOT_FOUND`: 내 요청이 없음
  - 409 `ALREADY_HANDLED`: 이미 실행되거나 만료됨

#### G-6. 탈퇴 미리 보기 `GET /api/teams/{teamId}/leave/preview`
- **화면**: C8 ⑤ [팀 나가기] 확인 창 "완료하지 않은 업무 N건이 다른 팀원에게 자동 배정됩니다."
- **권한**: 팀원
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| openTaskCount | int | ○ | 완료하지 않은 담당 건수 |
| canLeave | boolean | ○ | |
| blockedReason | string | NULL 가능 | 팀장이면 `LEADER_CANNOT_LEAVE` → "팀장 교체를 마친 뒤 나갈 수 있습니다" + [팀장 교체로] |

#### G-7. 팀 나가기 `POST /api/teams/{teamId}/leave`
- **화면**: C8 ⑤ 확인 창 [나가기] → B2 (F15-1)
- **권한**: 팀장 외 팀원
- **Request Body**: 없음
- **Response 200**: `{ "autoAssignedCount": 2, "returnedToUnassignedCount": 0 }`
- **실패**: 409 `LEADER_CANNOT_LEAVE`
- **처리**: `team_member`를 LEFT로 바꿉니다(다시 참여 가능). 이어서 나간 사람 처리를 합니다(erd 3장, `MemberExitService`).
  - 완료하지 않은 업무를 자동 배정합니다.
  - 대기 중인 요청과 제안을 취소합니다.
  - 진행 중인 투표의 명단에서 빼고 표를 무효로 합니다.
  - 활동 기록(MEMBER_LEFT)을 남깁니다.

---

### H. 투표

#### H-1. 투표 목록 `GET /api/teams/{teamId}/votes`
- **화면**: C6 (F13, F14, F16, F17)
- **권한**: 팀원
- **Response 200**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| myTurn | VoteCard[] | ○ | 내가 할 투표. 남은 시간이 적은 순 |
| others | VoteCard[] | ○ | 다른 진행 중인 투표. 이미 투표했거나 투표권이 없는 것 |
| closed | ClosedVoteCard[] | ○ | **최근 7일 안에 끝난 투표**, 최근순 (사용자 결정 2026-12-23, Q3). 화면은 접힌 그룹으로 보여 줍니다 |
| election | ElectionCard | NULL 가능 | 진행 중인 팀장 교체의 지원·지명 단계 카드. VOTING 단계의 선출 투표는 `myTurn`이나 `others`에 VoteCard로 나옵니다 |
| serverTime | string(시각) | ○ | |

`myTurn`에 들어가는 것
- 내가 투표권자인데 아직 하지 않은 투표
- RECONFIRM 단계에서 내가 표를 바꿀 수 있는 투표
- DECIDING 단계에서 내가 결정할 투표

**VoteCard**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| voteId | long | ○ | | `vote.id` |
| type | string | ○ | `DELETE_TEAM` / `KICK_MEMBER` / `ASSIGN_REQUEST` / `LEADER_ELECTION` | `vote.purpose` |
| kind | string | ○ | `YES_NO` / `CANDIDATE` | `vote.kind` |
| round | int | ○ | 1 본투표, 2 재투표 | `vote.round` |
| stage | string | ○ | `OPEN` / `RECONFIRM`(동률 재확인) / `DECIDING`(최종 결정 대기) | `vote.stage` |
| deadline | string(시각) | ○ | 지금 단계의 마감 | `vote.deadline` |
| subject.task | {taskId, title} | NULL 가능 | ASSIGN_REQUEST일 때 | `assign_request.task_id` |
| subject.target | UserRef | NULL 가능 | KICK_MEMBER 대상 | `team_request.target_user_id` |
| subject.openTaskCount | int | NULL 가능 | KICK_MEMBER 대상의 미완료 업무 수(결과 설명 "업무 N건") | |
| requester | UserRef | NULL 가능 | 요청한 사람(ASSIGN_REQUEST는 담당자가 될 사람) | `team_request.requester_id` / `assign_request.requester_id` |
| candidates | array | NULL 가능 | CANDIDATE일 때 `[{user, appliedAt}]`, 지원 순 | `election_candidate` |
| votedCount | int | ○ | 투표한 인원(무효 제외) | `ballot` 수 |
| voterCount | int | ○ | 투표권자 수(명단에서 빠진 사람 제외) | `vote_voter` 수 |
| amVoter | boolean | ○ | false면 "투표권이 없습니다" | |
| myVote | object | NULL 가능 | 내 표 `{choice, candidateUserId}`. 본인에게만 보입니다 | 내 `ballot` |
| can.vote | boolean | ○ | OPEN이고 투표권자이고 아직 안 함 | |
| can.changeVote | boolean | ○ | RECONFIRM이고 내가 투표함 | |
| can.decide | boolean | ○ | DECIDING이고 내가 팀장 | |

- 진행 중에는 찬성·반대 수를 주지 않고, 결과가 나온 뒤에만 집계 숫자를 줍니다.
- 개인별 표는 어디에도 주지 않습니다(F13).

**ClosedVoteCard**: VoteCard의 voteId, type, kind, round, subject, requester에 아래 필드를 더합니다.

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| result | string | ○ | `PASSED` / `REJECTED` / `NO_RESPONSE`(응답자 0명이라 부결) / `ELECTED` / `CANCELLED`(대상 업무 삭제 등으로 결과 없이 닫힘) | `vote.result` (NULL이면 CANCELLED) |
| yesCount, noCount | int | NULL 가능 | 찬반 투표일 때 | `vote.yes_count`, `no_count` |
| elected | UserRef | NULL 가능 | 선출된 사람 | `vote.elected_user_id` |
| decidedByLeader | boolean | ○ | 팀장이 최종 결정했는지 | `vote.decided_by IS NOT NULL` |
| closedAt | string(시각) | ○ | | `vote.closed_at` |

**ElectionCard**

| 필드 | 자료형 | 필수 | 설명 | DB |
|---|---|:-:|---|---|
| electionId | long | ○ | | `leader_election.id` |
| phase | string | ○ | `APPLYING` / `NOMINATING` / `VOTING` | `status` |
| trigger | string | ○ | `LEADER_REQUEST` / `ABSENCE` / `LEADER_KICKED` | `trigger_type` |
| applyDeadline | string(시각) | ○ | 연장되면 바뀝니다 | `apply_deadline` |
| extended | boolean | ○ | 지원자 0명이라 연장됨 → "지원 기간이 12시간 연장되었습니다" | |
| voteHours | int | ○ | 선출 투표 시간 | `vote_hours` |
| candidates | array | ○ | `[{user, appliedAt}]` | `election_candidate` |
| appliedByMe | boolean | ○ | "지원함" 표시 | |
| can.apply | boolean | ○ | APPLYING이고, 팀장 외 팀원이고, 아직 지원하지 않음 | |
| nomination | object | NULL 가능 | 대기 중인 지명 `{nominationId, nominee, deadline}` | `election_nomination` PENDING |
| can.nominate | boolean | ○ | NOMINATING이고, 내가 팀장이고, 대기 중인 지명이 없음 | |
| nominatableUsers | UserRef[] | NULL 가능 | 팀장에게만. 이번 교체에서 거절하지 않은 팀장 외 팀원 | |
| can.respondNomination | boolean | ○ | 내가 지명받음 | |

#### H-2. 투표하기 `POST /api/teams/{teamId}/votes/{voteId}/ballots`
- **화면**: C6 [찬성] [반대], 또는 후보 선택 + [투표]
- **권한**: 그 투표의 투표권자(`vote_voter`에 있고 빠지지 않음). 팀장도 1표입니다.
- **Request Body**: 둘 중 하나만 보냅니다.

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| choice | string | YES_NO면 ○ | `YES` / `NO` | `ballot.choice` |
| candidateUserId | long | CANDIDATE면 ○ | 그 선출의 지원자 | `ballot.candidate_user_id` |

- **Response 201**

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| votedCount | int | ○ | |
| voterCount | int | ○ | |
| stage | string | ○ | 지금 단계. 전원이 투표해서 동률이면 RECONFIRM |
| closed | boolean | ○ | 전원이 투표해서 바로 끝났는지 |
| result | string | NULL 가능 | 바로 끝났으면 결과 |

- **실패**

| HTTP | code | 경우 |
|---|---|---|
| 400 | `VALIDATION_FAILED` | 종류에 맞지 않는 값, 지원자가 아닌 후보 |
| 403 | `FORBIDDEN` | 투표권자가 아님 |
| 409 | `ALREADY_VOTED` | 이미 투표함(재확인 단계에서는 H-3을 씀) |
| 409 | `VOTE_CLOSED` | OPEN 단계가 아니거나 마감됨 |

#### H-3. 재확인 중 표 바꾸기 `PUT /api/teams/{teamId}/votes/{voteId}/ballots/me`
- **화면**: C6 동률 재확인 카드 [표 바꾸기] (F13, 6시간)
- **권한**: 그 투표에 이미 투표한 사람
- **Request Body**: H-2와 같습니다.
- **Response 200**: `{ "changed": true, "deadline": "..." }`
- **[그대로 두기]**: 서버를 부르지 않습니다. 재확인이 끝날 때 기존 표를 그대로 셉니다.
- **실패**
  - 403 `FORBIDDEN`: 투표하지 않은 사람
  - 409 `VOTE_CLOSED`: RECONFIRM 단계가 아님
- **처리**: `ballot`의 값과 `changed_at`을 바꿉니다.

#### H-4. 최종 결정 `POST /api/teams/{teamId}/votes/{voteId}/decide`
- **화면**: C6 최종 결정 카드 (재투표까지 동률)
- **권한**: 팀장
  - 팀장이 없는 투표는 서버가 자동으로 결정하므로 이 API를 쓰지 않습니다(F13, F16-3, F17-1).
- **Request Body**: 둘 중 하나만 보냅니다.

| 필드 | 자료형 | 필수 | 검증 |
|---|---|:-:|---|
| result | string | YES_NO면 ○ | `PASSED` / `REJECTED` |
| electedUserId | long | CANDIDATE면 ○ | 동률인 후보 중 한 명 |

- **Response 200**: ClosedVoteCard
- **실패**
  - 400 `VALIDATION_FAILED`: 동률 후보가 아님
  - 403 `FORBIDDEN`
  - 409 `VOTE_CLOSED`: DECIDING 단계가 아님
- **처리**: `decided_by`, `result`, `closed_at`을 채우고 결과를 실행합니다. 활동 기록(VOTE_RESULT)을 남깁니다.

---

### I. 팀장 교체

#### I-1. 교체 시작 `POST /api/teams/{teamId}/leader-election`
- **화면**: C8 ④ [교체 시작] → 확인 창 (F16-1)
- **권한**: 팀장
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| voteHours | int | ○ | 1~24(추천안) | `leader_election.vote_hours` |

- **Response 201**: `{ "electionId": 3, "phase": "APPLYING", "applyDeadline": "2026-12-23T06:00:00+09:00" }`
- **실패**
  - 400 `VALIDATION_FAILED`
  - 403 `FORBIDDEN`
  - 409 `ELECTION_IN_PROGRESS`

#### I-2. 다음 팀장 지원 `POST /api/teams/{teamId}/leader-election/apply`
- **화면**: C6 지원 카드 [지원하기] (F16-2)
- **권한**: 팀장 외 팀원. APPLYING 단계의 지원 마감 전에만 됩니다.
- **Request Body**: 없음
- **Response 201**: `{ "candidates": [ { "user": UserRef, "appliedAt": "..." } ] }`
- **실패**
  - 403 `FORBIDDEN`: 팀장이 지원함
  - 404 `NOT_FOUND`: 진행 중인 교체가 없음
  - 409 `DUPLICATE_PENDING`: 이미 지원함
  - 409 `VOTE_CLOSED`: 지원 기간이 끝남

#### I-3. 지명 `POST /api/teams/{teamId}/leader-election/nominations`
- **화면**: C6 지명 카드 [지명하기] + 팀원 선택 (지원자 0명, 기존 팀장 있음)
- **권한**: 팀장. NOMINATING 단계이고 대기 중인 지명이 없을 때만 됩니다.
- **Request Body**

| 필드 | 자료형 | 필수 | 검증 | DB |
|---|---|:-:|---|---|
| nomineeId | long | ○ | 팀장 외 ACTIVE 팀원이고, 이번 교체에서 거절하지 않은 사람 | `election_nomination.nominee_id` |

- **Response 201**: `{ "nominationId": 4, "nominee": UserRef, "deadline": "2026-12-23T06:00:00+09:00" }`
  - 응답 기한은 **12시간**입니다(사용자 결정 2026-12-23, Q8).
- **실패**
  - 400 `VALIDATION_FAILED`: 대상 오류
  - 403 `FORBIDDEN`
  - 409 `DUPLICATE_PENDING`: 대기 중인 지명이 있음
  - 409 `VOTE_CLOSED`: NOMINATING 단계가 아님
- **처리**
  - 12시간 안에 응답하지 않으면 예약 작업이 거절(REJECTED)로 처리합니다.
  - 팀장은 다시 지명할 수 있습니다. 지명할 사람이 남지 않으면 교체를 취소합니다.

#### I-4. 지명 수락 `POST /api/teams/{teamId}/leader-election/nominations/{nominationId}/accept`
- **화면**: C6 지명 카드 [수락]
- **권한**: 지명받은 본인
- **Response 200**: `{ "newLeader": UserRef }`
  - 팀장 교체가 확정됩니다(F16-4). 기존 팀장은 이제 팀을 나갈 수 있습니다.
- **실패**
  - 403 `FORBIDDEN`
  - 409 `ALREADY_HANDLED`: 거절됐거나 만료됨

#### I-5. 지명 거절 `POST /api/teams/{teamId}/leader-election/nominations/{nominationId}/reject`
- **화면**: C6 지명 카드 [거절]
- **권한**: 지명받은 본인
- **Response 200**: `{ "electionCancelled": false }`
  - 지명할 사람이 남지 않아 교체가 취소되면 true입니다.
- **실패**: I-4와 같습니다.

---

## 3. 테이블 열과 API 필드의 대응

### 3-1. 이름 규칙
- **이름 바꾸기**: 열 이름 snake_case → 필드 이름 camelCase
  - 예: `due_date` → `dueDate`, `created_at` → `createdAt`
- **PK**: `id` → `{테이블}Id`
  - 예: `task.id` → `taskId`, `assign_request.id`·`team_request.id` → `requestId`
- **사람을 가리키는 FK**: `*_user_id`, `*_by`, `requester_id` 같은 열은 `UserRef` 객체로 바꾸고, 이름에서 `_id`를 뺍니다.
  - 예: `created_by` → `createdBy`, `requester_id` → `requester`
- **요청 본문에서 사람을 가리킬 때**: ID 숫자를 씁니다.
  - 예: `targetUserId`, `nomineeId`, `userIds`
- **상태 값**: DB 코드를 그대로 씁니다. 필드 이름이 다른 곳은 3-2에 있습니다.
- **기한 열**: 화면이 남은 시간을 세는 `expires_at`은 모두 **`deadline`**으로 이름을 통일합니다. 예외는 초대의 `expires_at`으로, 초대 만료일로 보여 주므로 `expiresAt`입니다.

### 3-2. 이름이 다르거나 계산되는 값

| 테이블.열 | API 필드 | 차이 |
|---|---|---|
| `users.display_name` | `displayName` | |
| `users.email_verified_at` | `emailVerified` (boolean) | NULL이 아니면 true |
| `users.last_team_id` | `lastTeamId`, `lastTeamLost` | 접근할 수 없는 팀이면 null로 주고 `lastTeamLost=true` |
| `users.locked_until` | 오류의 `retryAfter` | |
| `users.password_hash`, `failed_login_count` | (내보내지 않음) | |
| `refresh_token.token_hash` | 쿠키 `refresh_token` | 원문은 쿠키로만, DB에는 해시 |
| `email_verification_token.token_hash`, `password_reset_token.token_hash` | 요청의 `token` | 원문을 받아 해시로 찾음 |
| `email_verification_token.created_at` | `sentAt`, `nextAvailableAt`, `remainingToday` | 재발송 제한 계산 |
| `pending_invite` | `pendingInviteSaved`, `pendingInviteTeamName`, `autoJoin` | |
| `team.leader_user_id` | `leader` (UserRef), `role` (`LEADER`/`MEMBER`) | role은 계산값. `team_member`에는 역할 열이 없음(erd B3) |
| `team.created_by`, `deleted_at`, `version` | (내보내지 않음) | 삭제된 팀은 410 |
| `team_member.status`, `rejoin_blocked`, `left_at` | `UserRef.left`, 참여 오류 `REJOIN_BLOCKED` | 나간 방식은 내보내지 않음(Q11) |
| `team_member.joined_at` | `members[].joinedAt` | |
| ACTIVE `team_member` 수 | `memberCount` | 계산 |
| `invite.link_token` | `inviteUrl`, Path `{token}` | 주소로 조립 |
| `invite.code` | `code` | 입력할 때 대소문자, 공백, `-`를 무시 |
| `invite.validity` | `validity`, 팀 생성 때는 `inviteValidity` | |
| `invite.expires_at` | `expiresAt` | |
| `invite.revoked_at` | 오류 `INVITE_INVALID` | |
| `task.due_date` | `due.dueDate` | 마감일은 `Due` 객체 안 |
| `task.status` | `status` | 업무 전체 상태 |
| `task.unassigned` | `unassigned` | true면 홈 ③ '담당자 없는 업무' |
| `task.deleted_at` | 오류 `TASK_DELETED`, 기록의 `task.deleted` | |
| `task.version` | `version` | E-2·E-3에서만 |
| (계산) | `due.dueLabel`, `due.dueLevel` | KstClock |
| `task` (팀 생성 때) | `assignments[]` | F3의 '과제'. 팀 생성 때 `task` 행이 됨 |
| `task_assignment.user_id` | `assignees[].user` | |
| `task_assignment.status` | `assignees[].status`, 홈의 `myStatus`, F-7의 `status` | 담당자별 상태 |
| `task_assignment.source` | `autoAssigned` (boolean), `can.refuse` | `source='AUTO'`만 true. 다른 값은 내보내지 않음 |
| `task_assignment.assigned_at` | `assignees[].assignedAt` | 업무 상세에서만 |
| `task_assignment.ended_at`, `end_reason`, `status_changed_at` | (내보내지 않음) | 담당 중인 행만 `assignees`에 들어감 |
| `assign_offer.user_id` | `offers[].user`, 요청의 `userIds`·`offerUserIds` | |
| `assign_offer.offered_by` | `offeredBy` | |
| `assign_offer.expires_at` | `deadline` | |
| `assign_offer.status`, `responded_at` | (내보내지 않음) | 대기 중인 제안만 목록에 나옴 |
| `assign_request.requester_id` | `requester` | |
| `assign_request.status` | `myRequest.status` | `APPROVED`·`CANCELLED`는 내보내지 않음(담당자가 되거나 사라짐) |
| `assign_request.requested_at`, `expires_at` | `requestedAt`, `deadline` | |
| `assign_request.reject_reason` | `rejectReason` | |
| `assign_request.handled_by`, `handled_at` | (내보내지 않음) | |
| `team_request.type` | `type`, 요청함의 `kind` | 요청함은 담당 요청과 합쳐서 `kind`(`ASSIGN_REQUEST`가 더해짐) |
| `team_request.target_user_id` | `targetUserId`(요청), `target`(응답) | |
| `team_request.status` | `status`, 팀 화면의 `kickVote`·`myKickRequest`·`deleteRequest` | |
| `team_request.expires_at` | `deadline` | |
| `team_request.accepted_by`, `accepted_at` | (내보내지 않음) | |
| `leader_kick_request` 행 | `leaderKick.requestCount`, `requestedByMe`, `deadline` | 요청자 이름은 내보내지 않음(Q10) |
| `vote.purpose` | `type` | |
| `vote.kind`, `round`, `stage`, `deadline` | 같은 이름 | |
| `vote.result` | `result` | 결과 없이 닫힌 투표는 `CANCELLED`로 표시 |
| `vote.yes_count`, `no_count` | `yesCount`, `noCount` | 끝난 투표에서만 |
| `vote.elected_user_id` | `elected` | |
| `vote.decided_by` | `decidedByLeader` (boolean) | |
| `vote.team_request_id`, `assign_request_id`, `election_id` | `subject`, `requester` | 대상의 내용으로 풀어서 줌 |
| `vote.parent_vote_id` | (내보내지 않음) | `round=2`로 표시 |
| `vote_voter` 행 | `voterCount`, `amVoter` | `removed_at IS NULL`만 셈 |
| `ballot` 행 | `votedCount`, `myVote`, 요청의 `choice`·`candidateUserId` | 남의 표는 내보내지 않음(F13) |
| `leader_election.status` | `phase` | `DONE`·`CANCELLED`는 진행 중 목록에 나오지 않음 |
| `leader_election.trigger_type` | `trigger` | |
| `leader_election.apply_deadline`, `vote_hours` | `applyDeadline`, `voteHours` | |
| `election_candidate` | `candidates[]` (`{user, appliedAt}`), `appliedByMe` | |
| `election_nomination.nominee_id`, `expires_at` | `nominee`, `deadline` | |
| `leader_absence` | (내보내지 않음) | 서버 내부 판정용 |
| `activity_log.id` | `logId`, `nextCursor` | |
| `activity_log.actor_user_id`, `on_behalf_of_user_id`, `target_user_id` | `actor`, `onBehalfOf`, `target` | |
| `activity_log.task_id`, `task_title` | `task.taskId`, `task.title` | 제목은 기록 당시의 사본 |
| `activity_log.detail` | `detail` | JSON 그대로 |

### 3-3. 계산해서 주는 값 (테이블에 없음)

| 필드 | 계산 | 근거 |
|---|---|---|
| `serverTime` | 서버 현재 시각(KST) | architecture 5-4 |
| `due.dueLabel`, `due.dueLevel` | 오늘(KST)과 `due_date` 비교 | features 0-2 |
| `progressRate` | 완료 업무 ÷ 진행 중인 업무 | F11 |
| `pendingCount`, `hasOffer` | 받은 제안 + 하지 않은 투표 + (팀장이면) 처리할 요청 | ui-spec 1-3 |
| `badges.*`, `banners[]` | 위와 같은 집계 | C0 |
| `openTaskCount` | 담당 중이고 완료하지 않은 배정 수(업무량) | erd C2 |
| `requiredCount` | floor(팀장 외 ACTIVE 수 ÷ 2) + 1 | F14-3 |
| `can.*`, `blockedReason` | 권한표 + 현재 상태 | features 0-1 |
| `linkedPendingCount`, `taskCount`, `soleMember` | 확인 창 미리 보기 숫자 | ui-spec 1-3 |

---

## 4. 결정 사항과 남은 확인 사항

### 4-1. 이 문서를 쓰면서 정한 정책 (사용자 결정 2026-12-23)

| # | 결정 | 반영한 API |
|---|---|---|
| Q2 | 거절 사유는 200자까지 직접 입력(선택). 요청자가 다시 요청하거나 담당자가 될 때까지 보여 줌 | F-5, D-2·E-2의 `myRequest` |
| Q3 | 투표 탭 아래에 최근 7일 안에 끝난 투표를 그룹으로 보여 줌(결과와 집계만) | H-1 `closed` |
| Q4 | 배정 제안을 여러 명에게 한꺼번에 보낼 수 있음 | E-1 `offerUserIds`, E-6 `userIds` |
| Q7 | 거절된 뒤 바로 다시 요청할 수 있음 | F-1 |
| Q8 | 지명 응답 기한은 12시간, 지나면 거절로 봄 | I-3 |
| Q9 | 팀장이 없는 동안 초대 정보는 모든 팀원이 보고, 변경·재발급은 새 팀장부터 | C-4, C-5, C-6 |
| Q10 | 팀장 내보내기의 요청 수·과반 기준·남은 시간은 팀장 외 팀원만 봄. 요청자 이름은 비공개 | D-6 `leaderKick` |
| Q11 | 팀에서 나가게 된 사람에게 사유를 알리지 않음(팀 삭제 포함, 문구 하나) | 410 `NOT_A_MEMBER`, A-5 `lastTeamLost` |
| Q15 | 팀장이 없는 동안의 담당 요청과 팀 삭제·내보내기 요청은 12시간을 기다리지 않고 바로 팀원 투표를 시작함. 잠수 횟수에는 세지 않음 | F-1, G-1, G-4 |

### 4-2. 남은 확인 사항

| # | 내용 | 영향을 받는 API |
|---|---|---|
| ~~Q5~~ | 결정됨(AI 판단, 사용자 위임 2026-12-28): 권한 없으면 숨김, 상태로 막히면 비활성 + `blockedReason` | 0-8 |
| ~~Q12~~ | 결정됨(AI 판단, 사용자 위임 2026-12-28): 3시간 이하 RED, 6시간 이하 ORANGE | D-1 `*Level` |
| ~~Q13~~ | 결정됨(AI 판단, 사용자 위임 2026-12-28): 자기 지정은 활동 기록에 남기지 않음 | F-6, D-5 |
| ~~Q14~~ | 결정됨(AI 판단, 사용자 위임 2026-12-28): 자기 지정은 잠수 판정의 '다시 활동' | F-6 |
| T11 | 배포 환경(같은 도메인 여부, 운영 메일) | 쿠키 설정, `inviteUrl` 기준 주소 |

### 4-3. Claude가 정한 기술 기본값 (바꿀 수 있음)
기능 정책이 아니라 API 모양에 관한 결정입니다. 바꾸고 싶으면 알려 주세요.

| 결정 | 이유 |
|---|---|
| 참여한 적 없는 팀은 404, 나간 팀은 410 | 팀이 있는지를 남에게 알리지 않고, 나간 사람에게는 E4로 안내합니다 |
| 로그인 잠금과 재발송 제한은 429 + `retryAfter` | 화면이 남은 시간을 보여 줄 수 있습니다 |
| 여러 명에게 보내는 배정 제안은 전부 성공하거나 전부 실패 | 일부만 보내진 상황은 화면에서 설명하기 어렵습니다 |
| [그대로 두기]는 서버를 부르지 않음 | 기존 표를 그대로 세면 되므로 저장할 값이 없습니다 |
| `version`은 업무 수정에서만 주고받음 | 여러 사람이 같은 내용을 고칠 수 있는 곳은 업무뿐입니다. 다른 동작은 서버가 상태로 막습니다 |
| 진행 중인 투표는 찬반 수를 주지 않고, 끝난 뒤에만 줌 | 개인별 표 비공개(F13)와 같은 취지입니다. 진행 중 집계가 투표에 영향을 주지 않게 합니다 |
| 업무를 삭제하면 그 업무로 생긴 진행 중 투표를 결과 없이 닫음 | 대상이 없어진 투표를 남겨 두지 않습니다 |
| 받은 배정 제안 기한이 지나 퇴출된 뒤에는 410을 받음 | 퇴출이 먼저 실행되므로 제안 API보다 팀 검사가 앞섭니다 |
