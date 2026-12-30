# 팀플랜 코드 리뷰 (2026-12-29)

> 범위: 업무 등록(E-1), 조회(D-2 홈, E-2 상세), 수정·삭제(E-3·E-4), 상태 변경(F-7)과 그에 붙은 담당 요청·자기 지정(F-1·F-6), 담당자 빼기(E-5)의 백엔드·프론트엔드
> 기준: `CLAUDE.md`(개발 업무), `docs/api-spec.md`, `docs/features.md`(정책 기준), `docs/erd.md`, `docs/development-plan.md`
> 원칙: **소스 코드는 고치지 않았습니다.** 이 문서는 문제와 근거, 수정 방향만 적습니다.
> 대상 코드: 작업 트리 기준(커밋 `1826253` + 커밋하지 않은 인증 변경)

## 0. 읽는 법

### 0-1. 확인 수준

| 표시 | 뜻 |
|---|---|
| **재현됨** | 실제로 실행해서 문제가 나는 것을 봤습니다 |
| **코드로 확인** | 코드 경로를 끝까지 따라가 문제가 난다고 판단했지만, 앱 전체를 실행해서 재현하지는 않았습니다 |
| **가능성** | 특정 조건(동시 요청 등)에서만 납니다. 재현하지 못했습니다 |
| **문제 없음** | 명세와 대조해서 맞다고 확인했습니다 |

### 0-2. 수정 필요성

| 표시 | 뜻 |
|---|---|
| **수정 필요** | 사용자에게 잘못된 결과(500, 잘못된 표시)가 납니다 |
| **수정 권장** | 지금은 드물지만 명세(0-10 동시 요청 등)와 어긋나거나 유지보수 위험이 있습니다 |
| **선택** | 품질 개선. 고치지 않아도 기능은 맞습니다 |
| **불필요** | 고칠 필요가 없습니다(정해진 결정이거나 영향이 없음) |

### 0-3. 이번에 실제로 한 검증

| 검증 | 방법 | 결과 |
|---|---|---|
| 백엔드 테스트 전체 | `gradlew cleanTest test` (캐시 없이 다시 실행, `teamplan_test` 사용) | 7개 클래스, 64개 테스트 모두 통과 |
| R1 DB 충돌 재현 | `teamplan_test`에서 트랜잭션을 연 뒤 SQL을 실행하고 `ROLLBACK` (데이터 변경 없음) | `ERROR 1062 Duplicate entry '6-2-1' for key 'assign_request.uk_assign_request_pending'` |
| 명세 대조 | api-spec 0-3~0-10, E-1~E-5, F-1, F-6, F-7, D-2와 features 0-1, F6~F9를 코드와 줄 단위로 대조 | 아래 표 |
| 중복·미사용 | 저장소 전체 grep (`trimToNull`, `codePointCount`, `synchronized`, `@Valid`, 미사용 필드) | 아래 3장 |

**검증하지 못한 것**
- 앱 서버와 화면을 띄워 브라우저로 R1을 재현하지는 않았습니다(개발 DB `teamplan_dev`에 데이터가 생기기 때문). DB 수준 재현과 코드 경로 추적으로 판단했습니다.
- R2(동시 요청)는 스레드 두 개로 동시에 보내야 재현됩니다. 테스트 코드를 추가할 수 없어 재현하지 않았습니다.
- 프론트엔드는 `next build`나 브라우저 확인을 하지 않았고, 코드만 읽었습니다.

---

## 1. 요약

| ID | 분류 | 내용 | 확인 수준 | 수정 필요성 |
|---|---|---|---|---|
| R1 | 예외 처리 | 12시간이 지난 담당 요청(또는 24시간이 지난 배정 제안)이 DB에 PENDING으로 남아 있으면, 다시 요청할 때 **500**이 나고, 화면에는 "요청 중"과 [담당 요청]이 함께 보임 | 재현됨(DB, 테스트) | **수정 완료** (A안, 2026-12-29) |
| R2 | 동시성 | `@Transactional` 메서드에 붙인 `synchronized`는 커밋 전에 잠금이 풀려서 중복 처리를 막지 못함. 업무 수정은 나중 요청이 앞 요청을 덮어쓸 수 있고, 이중 승인은 409 대신 500 | 재현됨(동시 요청 테스트) | **수정 완료** (1A·2A, 2026-12-29) |
| R3 | 테스트 | E-1 업무 등록의 400(제목 누락·100자 초과·과거 마감일)과 활동 기록 테스트가 없음. R1 경로 테스트도 없음 | 코드로 확인 | **수정 완료** (2026-12-29) |
| R4 | 예외 처리 | JSON 형식 오류(잘못된 상태 값 등)는 팀원 검사보다 먼저 400이 됨 → api-spec 0-3 검사 순서와 다름 | 코드로 확인 | 선택 |
| R5 | 예외 처리 | Spring이 정한 4xx(405, 415 등)도 code가 `VALIDATION_FAILED`로 나감 | 코드로 확인 | 선택 |
| R6 | 중복 코드 | 공백 제거·글자 수 세기·제목/설명 검증이 4개 클래스에 복사되어 있음 | 코드로 확인 | **수정 완료** (3A, 2026-12-29) |
| R7 | 중복 코드 | 담당 배정 찾기 반복문, 팀장 검사가 여러 곳에 따로 있음 | 코드로 확인 | 선택 |
| R8 | 불필요한 코드 | `TaskService`의 쓰지 않는 필드 `teamMemberRepository` | 코드로 확인 | 선택(`TaskService` 수정이라 허락 필요) |
| R9 | 불필요한 기술 | `spring-boot-starter-validation`을 넣었지만 `@Valid` 등을 한 곳도 쓰지 않음 | 코드로 확인 | **수정 완료** (4A, 2026-12-29) |
| R10 | 주석 | 지금 코드와 맞지 않는 주석 3곳(dev-user-id, 가상 데이터, DB 연동 전) | 코드로 확인 | **수정 완료** (2026-12-29) |
| R11 | 성능 | 홈 조회 한 번에 업무 수에 비례해 쿼리가 많이 나감(N+1) | 코드로 확인 | 선택 |
| R12 | 프론트엔드 | 내 정보(summary)를 받기 전·받지 못했을 때 홈에서 상태를 바꾸면 `/assignees/null/status`로 요청이 나가 "입력값을 확인해 주세요."가 뜸 | 가능성 | 선택 |
| R13 | 보안 설정 | JWT 서명 키가 커밋되는 `application.yaml`에 있음 | 코드로 확인 | 불필요(사용자 결정 2026-12-29). 공유·배포 전에는 옮겨야 함 |
| R14 | 죽은 코드 | `body == null` 검사는 Spring이 먼저 400을 내서 실행되지 않음 | 코드로 확인 | 불필요 |

권한 검사와 업무 등록·상태 변경의 핵심 규칙은 명세와 맞습니다(2장).

---

## 2. 명세 대조: 문제 없음으로 확인한 항목

### 2-1. 권한 (features 0-1, api-spec 0-3)

| 동작 | 명세 권한 | 코드 위치 | 판정 |
|---|---|---|---|
| E-1 업무 등록 | 팀원 | `TaskService.java:67` `requireActiveMember`만 | 문제 없음 |
| E-2 업무 상세 | 팀원 | `TaskDetailService.java:63-65` | 문제 없음 |
| E-3 업무 수정 | 팀장, 등록자, **지금** 담당자 | `TaskDetailService.java:75-78` (`findActiveAssignment`라 담당에서 빠지면 403) | 문제 없음 |
| E-4 업무 삭제 | 팀장, 등록자 | `TaskDetailService.java:133-135` | 문제 없음 |
| E-5 담당자 빼기 | 팀장 | `AssigneeService.java:54-56` | 문제 없음 |
| F-1 담당 요청 | 팀장 외 팀원 | `AssignRequestService.java:62-64` | 문제 없음 |
| F-6 자기 지정 | 팀장 | `AssignRequestService.java:142` | 문제 없음 |
| F-7 상태 변경 | 본인 담당 건, 또는 팀장(대신) | `AssigneeService.java:76-79` | 문제 없음 |
| 지금 사용자 | 검증된 JWT의 sub만 (CLAUDE.md, 2026-12-29) | 모든 Controller가 `Long.valueOf(jwt.getSubject())`. `TokenUserPermissionTest`가 "본문의 사용자 ID 무시"를 확인 | 문제 없음 |
| 팀장 판단 | `team.leader_user_id`로만 (api-spec 0-3) | `Team.isLeader` | 문제 없음 |
| 401 | 토큰 없음·무효·만료 | `SecurityConfig.java:97-105`, sub 형식 검사 `:155-156` | 문제 없음 |

### 2-2. 업무 등록 (E-1, F6-1)
- 공백 제거 → 빈 값이면 `REQUIRED`, 100자·2,000자 제한, 글자 수는 코드포인트로 셈(이모지 1자): `TaskService.java:70-88` — 명세 0-6과 같음
- 과거 마감일 `PAST_DATE`, 오늘은 허용(KST `KstClock.today()`): `TaskService.java:83` — 같음
- 검증을 모두 끝낸 뒤 저장(CLAUDE.md "검증이 끝나기 전에 저장하지 않음"): `:86-92` — 같음
- `TASK_CREATED` 활동 기록, 한 트랜잭션: `:64`, `:95-96` — 같음
- 응답 `{ task, offers: [] }`, 201: `TaskController.java:34` — 같음 (`offerUserIds`는 L5 범위로 미구현, development-plan에 기록됨)

### 2-3. 조회 (D-2, E-2)
- 홈 그룹 나누기(내 업무 → 담당자 없는 업무 → 다른 사람 업무), 받은 제안이 있는 업무는 ③에서 뺌: `HomeViewService.java:93-114`
- 정렬: 마감일 가까운 순, 마감일 없으면 뒤, 같으면 등록 순: `HomeViewService.java:148-166` — features F9와 같음
- 필터 `others`: 중복 합침, ACTIVE 팀원이 아니면 400 `NOT_A_TEAM_MEMBER`, 공동 담당은 한 명만 맞아도 포함: `:59-75`, `:138-145` — F10과 같음
- 상세의 `can` 7개, `pendingOffers`·`offerableUsers`는 팀장에게만: `TaskDetailService.java:169-212` — E-2 표와 같음
- 마감 표시(D-0·D-1 DANGER, D-2·D-3 WARN, 완료면 NONE): `KstClock.java:51-68` — 0-7 Due와 같음

### 2-4. 상태 변경 (F-7, F8)
- 같은 값이면 저장·기록 없이 200: `AssigneeService.java:92`
- 바뀌면 `status_changed_at`, 업무 상태 재계산, `STATUS_CHANGED` 기록(`detail.from/to`), 팀장이 대신 바꾸면 actor=팀장·onBehalfOf=담당자: `:93-105`
- 업무 전체 상태 계산(전원 할 일 → 할 일, 전원 완료 → 완료, 그 밖 → 진행 중, 0명 → 할 일 + 담당자 없음): `TaskStatusCalculator.java:25-48` — F8 완료 기준과 같음
- 잘못된 상태 값은 400(`MemberTaskApiTest` "잘못된_값은_400"으로 확인됨)

### 2-5. 프론트엔드
- 화면은 서버의 `can`, `dueLevel`, `status`만 보고 그림(권한을 화면에서 계산하지 않음): `HomeScreen.js:416-424`, `TaskDetailPanel.js:280-292`
- 실패 응답을 성공처럼 처리하지 않음: `api.js:126-140`(오류 본문이 없어도 `ApiError`), 동작 뒤 재조회 실패 시 기존 목록 유지 + 문구: `HomeScreen.js:71-72`
- 이중 클릭 방지(`useRef`): `TaskFormModal.js:24,52-55`, `HomeScreen.js:137-140`
- 409 `VERSION_CONFLICT`면 최신 내용을 다시 불러오고 안내: `TaskFormModal.js:77-81`, `TaskDetailPanel.js:112-117`
- 추가 라이브러리 없음(`package.json`: next, react, react-dom뿐) — CLAUDE.md 프론트엔드 규칙과 같음

---

## 3. 문제 상세

### R1. 기한이 지났지만 PENDING으로 남은 요청·제안 → 다시 요청하면 500 [수정 완료 2026-12-29]

> **처리 결과**: A안으로 고쳤습니다 (사용자 결정 2026-12-29). 아래 "수정 내용"을 보세요. 아래 근거의 줄 번호는 수정 전 기준입니다.

**근거 (실제 파일·메서드)**
- 서비스는 "대기 중"을 **상태 + 기한**으로 판단합니다.
  - `AssignRequest.java:51-52` `isPendingAt(now)`: `status == PENDING && now.isBefore(expiresAt)`
  - `AssignRequestService.java:71` 중복 검사가 `findPendingRequest(..., now)`(`:159-166`)를 씀 → 기한이 지나면 "대기 중 아님"
  - `AssignRequestService.java:75` 그래서 새 PENDING 행을 저장
- DB는 "대기 중"을 **상태만**으로 판단합니다.
  - `backend/db/02_create_tables.sql:142-145` `active_flag = IF(status = 'PENDING', 1, NULL)` + `UNIQUE (task_id, requester_id, active_flag)`
- 12시간이 지난 요청을 ESCALATED로 바꾸는 예약 작업은 L8에 넣기로 해서 아직 없습니다(development-plan L3·L8). 그래서 기한이 지난 요청은 PENDING으로 남습니다.
- 저장이 UNIQUE에 걸리면 `DataIntegrityViolationException` → `GlobalExceptionHandler.java:101-113` `handleOther` → **500 `INTERNAL_ERROR`**
- 배정 제안도 같은 구조입니다: `AssignOffer.java:51-52`, `AssignOfferService.java:97`(중복 검사) → `:110`(저장), DB `02_create_tables.sql:123-125`

**화면에서 보이는 모습**
- 홈: `findMyRequest`(`AssignRequestService.java:172-186`)는 상태만 보고 PENDING을 돌려주므로 "요청 중" 표시(`HomeScreen.js:391-392`). 동시에 `can.request`는 `isPendingAt` 기준이라 true(`HomeViewService.java:108-109`) → **"요청 중"과 [담당 요청] 버튼이 함께 보임**(`HomeScreen.js:416-418`). [요청 취소]는 `can.cancelRequest=false`라 사라짐.
- 업무 상세도 같습니다(`TaskDetailService.java:199-208`, `TaskDetailPanel.js:281-286`).
- [담당 요청]을 누르면 500 → "잠시 후 다시 시도해 주세요." (사용자는 해결할 방법이 없음)

**발생 조건**
1. 팀원이 담당 요청을 보냄
2. 팀장이 12시간 안에 처리하지 않음 (L8 전에는 아무것도 상태를 바꾸지 않음)
3. 같은 팀원이 같은 업무에 [담당 요청]을 다시 누름
- 개발 데이터로는: `03_insert_dev_data.sql`의 요청 2번(이서준 → 업무 6 "참고 문헌 정리", 기한 = 적재 시각 + 11시간). 데이터를 넣고 **11시간 뒤** 이서준으로 로그인하면 바로 이 상태가 됩니다. 요청 1번(박하은)은 4시간 뒤.
- 배정 제안: 팀장이 보낸 제안이 24시간 동안 응답 없이 남은 뒤, 같은 사람에게 다시 제안하면 500.

**확인 방법**
- DB 수준(이번에 실행함, ROLLBACK으로 데이터 변경 없음):
  ```sql
  START TRANSACTION;
  INSERT INTO assign_request (task_id, requester_id, status, requested_at, expires_at)
    VALUES (6, 2, 'PENDING', NOW() - INTERVAL 13 HOUR, NOW() - INTERVAL 1 HOUR);  -- 기한 지난 PENDING
  INSERT INTO assign_request (task_id, requester_id, status, requested_at, expires_at)
    VALUES (6, 2, 'PENDING', NOW(), NOW() + INTERVAL 12 HOUR);                    -- 서비스가 하는 저장
  ROLLBACK;
  -- 결과: ERROR 1062 Duplicate entry '6-2-1' for key 'assign_request.uk_assign_request_pending'
  ```
- API 수준(직접 해 볼 때): 테스트에서 `UPDATE assign_request SET expires_at = NOW() - INTERVAL 1 MINUTE WHERE id = 2`로 기한을 지난 상태로 만든 뒤 회원 2의 토큰으로 `POST /api/teams/1/tasks/6/assign-requests` → 지금은 500. `GET /api/teams/1/home`에서 업무 6의 `myRequest.status = "PENDING"`, `can.request = true`가 함께 나오는지 확인.

**수정 방향 (정책에 걸려 있어 사용자 결정이 필요합니다)**

features F7-1·F17-1은 "12시간이 지나면 팀원 투표로 넘어감"만 정하고, **투표 단계(L8)가 생기기 전의 동작**은 정하지 않았습니다.

| 안 | 내용 | 영향 |
|---|---|---|
| A (추천) | 중복 검사·`can`·`myRequest`를 모두 **상태(PENDING)** 기준으로 맞춤. 기한이 지난 요청은 L8 전까지 "요청 중(기한 지남)"으로 두고, 다시 요청하면 409 `DUPLICATE_PENDING`. 요청자는 [요청 취소] 뒤 다시 요청 가능 | 500이 사라지고 화면 표시가 하나로 맞음. L8에서 ESCALATED로 바뀌면 자연스럽게 이어짐. `cancelRequest`도 상태 기준으로 바꿔야 함 |
| B | 저장할 때 DB 충돌(`DataIntegrityViolationException`)을 잡아 409로 바꿈 | 500은 사라지지만 "요청 중 + [담당 요청]" 화면 모순은 남음 |
| C | 다시 요청할 때 기한 지난 이전 요청을 먼저 종료하고 새로 만듦 | 투표로 넘어가야 할 요청을 지우는 셈이라 F17(잠수 횟수)과 충돌할 수 있음 |

이유: A는 DB 제약(상태 기준)과 서비스 판단을 같게 만들어 원인을 없앱니다. B는 증상만 막습니다. 업무 삭제 시 취소(`cancelPendingRequestsOfTask`, `:202-211`)도 `isPendingAt` 기준이라, 기한이 지난 PENDING 요청은 업무를 지워도 PENDING으로 남습니다. A로 하면 함께 정리됩니다.

**수정 내용 (A안)**

| 판단 | 기준 | 바뀐 곳 |
|---|---|---|
| 다시 요청 중복 검사, 요청 취소, 홈·상세 `can.request`·`can.cancelRequest` | 상태(PENDING) | `AssignRequest.isPending()` 추가, `AssignRequestService.requestAssign`·`cancelRequest`·`findPendingRequest`, `HomeViewService`, `TaskDetailService` |
| 업무 삭제 시 함께 취소, `linkedPendingCount` | 상태(PENDING) | `AssignRequestService.cancelPendingRequestsOfTask`·`countPendingRequestsOfTask`, `AssignOfferService.cancelPendingOffersOfTask` |
| 배정 제안 중복 검사, 팀장의 `pendingOffers`·`offerableUsers` | 상태(PENDING) | `AssignOffer.isPending()` 추가, `AssignOfferService.findPendingOffersOfTask`·`findPendingOfferOfTask` |
| 팀장의 승인·거절, 요청함·배지 | 상태 + 12시간 (그대로) | 변경 없음 (F17-1) |
| 받은 사람의 수락·거절, 홈 ①, 상세 `myOffer` | 상태 + 24시간 (그대로) | `TaskDetailService`의 `myOffer`에 `isPendingAt` 확인을 따로 둠 |

- `TaskService.createTask`와 프론트엔드는 고치지 않았습니다. 화면은 서버의 `can`을 그대로 쓰므로 "요청 중 + [요청 취소]"로 바르게 나옵니다.
- 테스트 3개 추가: `MemberTaskApiTest` "기한이_지난_요청도_대기_중으로_보고_다시_요청하면_409", "기한이_지난_배정_제안은_받은_사람에게_보이지_않고_수락하면_409", `LeaderTaskApiTest` "기한이_지난_요청과_제안도_대기_중으로_보고_삭제하면_함께_취소한다"
- 검증: 수정 전 코드로 돌리면 새 테스트 2개가 실패(`409 기대, 500 받음`, `can.request false 기대, true 받음`). 수정 후 전체 67개 통과.
- 문서 반영: `features.md` F7-1, `api-spec.md` E-6·F-1·F-2, `development-plan.md` 결정 기록·L8

---

### R2. `synchronized` + `@Transactional`은 중복 처리를 막지 못함 [수정 완료 2026-12-29]

> **처리 결과** (결정 1A·2A, 사용자 결정 2026-12-29). 아래 근거의 줄 번호는 수정 전 기준입니다.
> - `synchronized` 12곳 제거. `task`·`task_assignment`·`assign_request` 엔티티에 `@Version`(erd 0-2). E-3은 저장 직후 `flush`해서 새 version을 응답하고, 충돌하면 409 `VERSION_CONFLICT`.
> - `@Version` 충돌 → `GlobalExceptionHandler.handleOptimisticLock`: 업무면 `VERSION_CONFLICT`, 그 밖은 `ALREADY_HANDLED`.
> - UNIQUE 위반 → 저장하는 5곳(담당 요청, 승인, 자기 지정, 배정 제안, 제안 수락)에서 `DuplicateKey.isViolated`로 키 이름을 확인해 409로 변환. 다른 DB 오류는 500 그대로.
> - **고치면서 새로 찾은 것**: 같은 업무에 담당 배정을 넣는 요청이 동시에 오면 MySQL **교착 상태**가 납니다(배정 INSERT의 외래 키 검사가 `task` 행에 공유 잠금을 걸고, 이어서 업무 상태를 갱신하며 같은 행에 쓰기 잠금을 요청). 처음 테스트에서 8건 중 7건이 500이었습니다. 이것도 "같은 업무를 동시에 바꿈"이므로 `handleLockFailure`가 409 `VERSION_CONFLICT`로 바꿉니다. 취소된 요청은 저장된 것이 없습니다.
> - 테스트: `ConcurrentTaskApiTest`(같은 version 동시 수정 8건 / [내가 맡기] 동시 8건 / 같은 요청 동시 승인 8건 → 성공 1건, 나머지 409, 500 없음, DB에 1건만). 5번 연달아 실행해 모두 통과.
> - 바뀐 동작: 업무 수정 화면을 연 사이에 다른 사람이 상태만 바꿔도 저장 시 409 → 최신 내용 다시 불러옴(1A에서 받아들인 단점).

**근거**
- 데이터를 바꾸는 메서드 12개에 `synchronized`가 붙어 있습니다: `TaskDetailService.java:71,129`, `AssigneeService.java:50,71`, `AssignRequestService.java:58,81,95,119,140`, `AssignOfferService.java:55,118,137`.
- 주석은 이것으로 중복을 막는다고 설명합니다: `AssignRequestService.java:39` "바꾸는 메서드는 synchronized로 같은 요청이 두 번 처리되지 않게 합니다(api-spec 0-10, **DB 연동 전**)".
- `@Transactional`은 Spring 프록시가 메서드를 감싸서 **메서드가 끝난 뒤** 커밋합니다. `synchronized` 잠금은 메서드가 끝나는 순간 풀립니다. 그래서 "잠금 해제 → 커밋" 사이에 다른 요청이 들어와 **아직 커밋되지 않은 이전 값**을 읽을 수 있습니다. 또한 서버를 두 대 이상 띄우면 `synchronized`는 아무 효과가 없습니다.
- 업무 수정의 version 비교는 메모리에서만 합니다: `TaskDetailService.java:119-121` → `Task.java:77-83`에서 1 증가. JPA `@Version`이나 `WHERE version = ?` 조건이 없어서 DB가 막아 주지 않습니다(development-plan L1.5 "Task.version은 @Version 대신 ... 기존 동작 유지"로 정한 방식).

**발생 조건과 결과**
| 상황 | 명세 (api-spec 0-10) | 지금 |
|---|---|---|
| 두 사람이 같은 version으로 거의 동시에 업무 수정 | 늦은 쪽 409 `VERSION_CONFLICT` | 둘 다 200, **앞 사람 수정이 사라질 수 있음** (DB가 막지 않음) |
| 팀장이 같은 요청을 두 탭에서 동시에 승인 | 늦은 쪽 409 `ALREADY_HANDLED` | `task_assignment` UNIQUE에 걸려 500 |
| 같은 팀원이 [담당 요청]을 두 번 빠르게 | 늦은 쪽 409 `DUPLICATE_PENDING` | `assign_request` UNIQUE에 걸려 500 |

- 두 번째·세 번째 줄은 development-plan L1.5 "남은 일"에 "UNIQUE에 걸리면 지금은 500, 409로 바꾸는 처리는 정하지 않았습니다"로 이미 적혀 있습니다. 첫 번째 줄(수정 덮어쓰기)은 DB 제약이 없어서 500도 아니고 **조용히** 덮어써지므로 더 위험합니다.
- 화면은 이중 클릭을 막으므로(2-5) 한 사람이 한 탭에서 일으키기는 어렵습니다. 두 사람·두 탭에서만 납니다.

**확인 방법**
- 테스트에서 `ExecutorService`로 같은 `PATCH /tasks/{id}`(같은 version)를 두 스레드에서 동시에 보내고, 둘 다 200인지와 최종 제목이 어느 쪽인지 확인합니다. 시간 창이 짧아 여러 번 반복해야 할 수 있습니다.
- 이번에는 테스트 코드를 추가할 수 없어 실행하지 않았습니다(확인 수준: 가능성).

**수정 방향**
- `synchronized`를 지우고(효과가 없고 오해를 부름), DB가 막게 합니다.
  - 업무 수정: `Task.version`에 JPA `@Version`을 붙이거나 `UPDATE ... WHERE id = ? AND version = ?`로 비교. **L1.5에서 정한 방식을 바꾸는 것이므로 사용자 확인 필요**(CLAUDE.md "DB 구조·결정 변경 시 질문").
  - UNIQUE 충돌: `DataIntegrityViolationException`을 409로 바꾸는 처리. development-plan에 "정하지 않음"으로 남은 결정이라 **사용자 확인 필요**.
- `synchronized` 제거만은 동작을 바꾸지 않는 정리라 단독으로 해도 됩니다(어차피 막지 못하므로).

---

### R3. 업무 등록(E-1)과 R1 경로의 테스트 부족 [수정 완료 2026-12-29]

> **처리 결과**: `MemberTaskApiTest`에 4개 추가 — 등록 성공(공백 정리, 201 응답 모양, `TASK_CREATED` 기록, 홈 ③에 표시), 입력 오류 400(공백 제목·과거 마감일·101자·2,001자·잘못된 날짜 형식, 저장 안 됨), 이모지 100자 통과·101자 400, 남의 팀 404·삭제된 팀 410. R1 경로 테스트는 R1에서 추가했습니다.

**근거**
- E-1을 부르는 테스트는 `TokenUserPermissionTest.java:81-87` 1건이고, "본문의 사용자 ID를 무시하는지"만 봅니다.
- 다음이 테스트로 확인되지 않습니다. development-plan 4장 "단계마다 MockMvc 테스트로 성공, 403, 400, 409를 확인"과 다릅니다.
  - 제목 누락·공백만 → 400 `REQUIRED`
  - 제목 101자 → 400 `TOO_LONG`, 이모지 포함 100자 → 201 (코드포인트로 세는지)
  - 어제 마감일 → 400 `PAST_DATE`, 오늘 → 201
  - 잘못된 날짜 문자열 → 400 `INVALID_FORMAT`(field `dueDate`)
  - 201 응답의 `task.unassigned=true`, `status=TODO`, `offers=[]`
  - `activity_log`에 `TASK_CREATED` 1행
  - 팀원이 아닌 팀 → 404, 나간 팀 → 410
- 수정(E-3)에는 400·409 테스트가 있습니다(`MemberTaskApiTest.java:77-111`). 등록만 빠졌습니다.
- R1(기한 지난 요청)과 홈 정렬(F9)도 테스트가 없습니다.

**확인 방법**: `grep -rn 'post("/api/teams/1/tasks")' backend/src/test` → 1건

**수정 방향**: `MemberTaskApiTest`에 위 경우를 추가합니다. 테스트 추가는 `createTask` 본문을 고치는 것이 아니므로 허락 없이 할 수 있습니다.

---

### R4. JSON 형식 오류가 팀원 검사보다 먼저 400이 됨 [선택]

**근거**
- api-spec 0-3: 401 → 403(이메일) → **404 → 410** → 403 → **400** → 409 순서.
- `@RequestBody`를 읽는 일은 Controller에 들어오기 전에 Spring이 하므로, 본문을 읽지 못하면 `HttpMessageNotReadableException` → `GlobalExceptionHandler.java:70-79` 400이 Service의 팀원 검사보다 먼저 나갑니다.
- `TaskCreateRequest.java:11-12` 주석은 순서를 지키려고 `@NotBlank`를 쓰지 않았다고 설명하지만, 형식 오류는 그 전에 걸립니다.
- 주소 값 오류(`others=abc`, `/tasks/abc`)도 같습니다(`:82-88`).

**발생 조건**: 내가 속하지 않은 팀 주소로 `{"status":"FOO"}`나 `{"dueDate":"2026-13-40"}`을 보내면 404 대신 400.

**확인 방법**: 회원 2의 토큰으로, 회원 2가 참여하지 않은 팀 ID(또는 없는 팀 ID 999)의 `PATCH /api/teams/999/tasks/1/assignees/2/status`에 `{"status":"FOO"}`를 보냅니다. 404가 아니라 400이 나오면 해당합니다.

**영향**: 팀의 존재 여부가 드러나지 않으므로(400은 팀 정보를 주지 않음) 보안 영향은 작습니다. 명세 순서와 다를 뿐입니다.

**수정 방향**: 상태 값을 문자열로 받고 Service에서 enum으로 바꾸면 순서가 맞습니다. 순서를 지키는 비용이 커서 **명세 쪽에 "본문 형식 오류는 예외"를 적는 것**도 방법입니다. 사용자가 고를 일입니다.

---

### R5. Spring 4xx 오류의 code가 모두 `VALIDATION_FAILED` [선택]

**근거**: `GlobalExceptionHandler.java:103-108` — 405 Method Not Allowed, 415 Unsupported Media Type 등도 `code: "VALIDATION_FAILED"`, `message: "입력값을 확인해 주세요."`로 나갑니다.

**발생 조건**: `PUT /api/teams/1/tasks/1`(허용하지 않는 메서드), `Content-Type: text/plain`으로 등록.

**영향**: 화면은 이런 요청을 보내지 않으므로 사용자 영향은 없습니다. API를 직접 부르는 사람이 오류를 잘못 이해할 수 있습니다. api-spec 0-5에 405·415 코드가 없으므로 **명세 추가 여부부터 정해야** 합니다.

---

### R6. 입력 정리·검증 코드 중복 [수정 완료 2026-12-29]

> **처리 결과** (결정 3A, `createTask` 수정 허락 2026-12-29): `common/service/TextInput`(`trimToNull`, `countChars`)을 만들고 `TaskService`·`TaskDetailService`·`AssignRequestService`·`AuthService`의 복사본 4벌을 지웠습니다. 업무 제목·설명·마감일 검증은 `TaskService.checkTitle`·`checkDescription`·`checkDueDate`로 모아 등록(E-1)과 수정(E-3)이 함께 씁니다. 제한값(100자, 2,000자)은 `TaskService`에만 있습니다. 동작이 같은지는 R3 테스트와 기존 수정·가입 테스트로 확인했습니다.

**근거**
| 코드 | 있는 곳 |
|---|---|
| `trimToNull` (같은 본문) | `TaskService.java:103-112`, `TaskDetailService.java:220-229`, `AssignRequestService.java:266-275`, `AuthService.java:288` |
| 글자 수(`codePointCount`) | `TaskService.java:115-117`, `TaskDetailService.java:231-233`, `AssignRequestService.java:128`, `AuthService.java:301` |
| `TITLE_MAX`, `DESCRIPTION_MAX` | `TaskService.java:45-46`, `TaskDetailService.java:49-50` |
| 제목·설명 검증과 오류 문구 | `TaskService.java:75-82`, `TaskDetailService.java:89-101` (문구까지 같음) |

**위험**: 제목 길이나 문구를 바꿀 때 한 곳만 고치면 등록과 수정의 규칙이 달라집니다. 지금은 내용이 같아서 버그는 아닙니다.

**확인 방법**: `grep -rn "private String trimToNull" backend/src/main` → 4개 파일

**수정 방향**: `common/service`에 입력 정리 클래스(예: `TextInput`의 `trimToNull`, `countChars`)를 하나 두고, 업무 제목·설명 검증은 `TaskService`의 메서드 하나로 모아 등록·수정이 함께 씁니다. **`TaskService.createTask` 본문을 바꾸므로 사용자 허락이 필요합니다**(CLAUDE.md, 사용자 결정 2026-12-28). 허락 전에는 `TaskDetailService`·`AssignRequestService` 쪽만 정리할 수 있습니다.

---

### R7. 담당 배정 찾기·팀장 검사의 반복 [선택]

**근거**
- 담당 중인 배정에서 한 사람 찾기: `TaskLookupService.java:44-52` `findActiveAssignment`가 공통으로 있는데, `HomeViewService.java:128-135` `findAssignmentOf`가 같은 반복문을 따로 둡니다(홈은 이미 읽은 목록을 재사용하려는 것이라 이유는 있음).
- 팀장 검사: `AssignRequestService.java:233-238` `requireLeader`가 있지만 `AssigneeService.java:54`, `AssignOfferService.java:59`, `InboxViewService.java:43`은 같은 `if`를 직접 씁니다.

**영향**: 동작은 같습니다. 팀장 판단 규칙이 바뀌면(예: 팀장 공백 기간, F14-3) 여러 곳을 고쳐야 합니다.

**수정 방향**: `TeamPermission`에 `requireLeader(teamId, userId)`를 두고 모두 그것을 부르게 합니다. L10(팀장 교체) 전에 하면 좋습니다.

---

### R8. 쓰지 않는 필드 [선택, 허락 필요]

**근거**: `TaskService.java:51` `private final TeamMemberRepository teamMemberRepository;` — 클래스 안에서 한 번도 쓰지 않습니다(`grep -c "teamMemberRepository\." TaskService.java` → 0). 팀원 여부는 `teamPermission.isActiveMember`로 확인합니다(`:140`).

**수정 방향**: 지웁니다. `createTask` 본문은 아니지만 같은 클래스이므로 허락을 받고 하는 편이 안전합니다.

---

### R9. 쓰지 않는 의존성 `spring-boot-starter-validation` [수정 완료 2026-12-29]

> **처리 결과** (결정 4A): `build.gradle`에서 `spring-boot-starter-validation`과 `spring-boot-starter-validation-test`를 지웠습니다. 지운 뒤에도 컴파일과 전체 테스트가 통과합니다.

**근거**: `backend/build.gradle`에 `spring-boot-starter-validation`과 `spring-boot-starter-validation-test`가 있지만, `backend/src/main`에 `@Valid`나 `jakarta.validation`을 쓰는 곳이 없습니다(grep 결과 0건). 검증은 모두 Service에서 직접 합니다(검사 순서를 지키려는 의도, `TaskCreateRequest.java:11-12`).

**영향**: 동작 영향은 없습니다. CLAUDE.md "현재 작업에 필요한 기술만 사용"과 어긋납니다.

**수정 방향**: 앞으로도 Service에서 검증한다면 지웁니다. 기술 스택(의존성) 변경이므로 사용자 확인 후 진행합니다.

---

### R10. 지금 코드와 맞지 않는 주석 [수정 완료 2026-12-29]

> **처리 결과**: 세 곳 모두 고쳤습니다(`TaskService` Javadoc은 허락 2026-12-29).

| 위치 | 주석 | 실제 |
|---|---|---|
| `TaskService.java:60` | "Controller가 application.yaml의 teamplan.dev-user-id를 넘김" | dev-user-id는 없어졌고 JWT sub를 넘김(2026-12-29) |
| `Task.java:60-61` | "지금은 가상 데이터만 씁니다. 담당 기능 단계에서 ... 부릅니다" | `TaskStatusCalculator`가 이미 부름 |
| `AssignRequestService.java:39` | "synchronized로 ... 두 번 처리되지 않게 합니다(DB 연동 전)" | DB 연동 후이고, 막지 못함(R2) |

**수정 방향**: 주석만 고칩니다. `TaskService.java:60`은 `createTask`의 Javadoc이므로 허락을 받습니다.

---

### R11. 홈 조회의 쿼리 수 (N+1) [선택]

**근거**: `HomeViewService.getHome`은 업무 하나마다
- 담당 배정 조회 2번: `:94`와 `toTaskRow` 안(`TaskService.java:122`) — 같은 쿼리를 두 번
- 사람 한 명마다(담당자 + 등록자) `toUserRef`가 회원·팀원 조회: `TaskService.java:136-140`
- 담당자 없는 업무마다 요청 조회 2번: `HomeViewService.java:107-108`

업무 20개, 업무당 담당자 2명이면 대략 150번 넘는 쿼리가 나갑니다. 홈은 동작할 때마다 다시 불러오고, 배너는 30초마다 부릅니다(`api.js:307`).

**영향**: 팀 정원이 최대 10명(F3)이라 지금 규모에서는 느리지 않을 가능성이 큽니다. 업무가 많아지면 느려집니다.

**확인 방법**: `spring.jpa.show-sql: true`를 켜고 홈을 한 번 불러 쿼리 수를 셉니다.

**수정 방향**: 팀의 담당 배정·요청을 한 번에 읽는 `findBy...In(taskIds)` 메서드를 두고 Map으로 나눕니다. 측정한 뒤 필요할 때만 합니다.

---

### R12. 내 정보가 없을 때 홈 상태 변경 [선택]

**근거**: `HomeScreen.js:46` `myUserId = summary ? summary.me.userId : null`, `:186` 상태 변경이 `myUserId`로 주소를 만듭니다. 홈 목록(`getHome`)과 summary는 따로 불러오므로, summary가 실패하거나 늦으면 `PATCH .../assignees/null/status` → 400 → "입력값을 확인해 주세요."

**발생 조건**: summary 요청만 실패하고 홈은 성공한 경우(일시적인 네트워크 오류 등). 재현하지 않았습니다.

**수정 방향**: `myUserId`가 없으면 ② 내 업무의 상태 선택 상자를 비활성으로 두고, summary를 다시 받은 뒤 켭니다.

---

### R13. JWT 서명 키가 커밋되는 설정 파일에 있음 [불필요, 배포 전 필요]

**근거**: `backend/src/main/resources/application.yaml`의 `teamplan.jwt.secret`. 이 파일은 git이 추적합니다.

**판단**: development-plan 5장 "서명 키는 실습용으로 `application.yaml`에 둠"(사용자 결정 2026-12-29)이므로 지금은 고치지 않습니다. 저장소를 공개하거나 배포하기 전에는 `application-local.yaml`이나 환경 변수 `TEAMPLAN_JWT_SECRET`로 옮기고 키를 새로 만들어야 합니다(이 키로 누구나 토큰을 만들 수 있음).

---

### R14. 실행되지 않는 `body == null` 검사 [불필요]

**근거**: `TaskDetailService.java:79-81`, `AssigneeService.java:80`. `@RequestBody`는 기본이 필수라서 본문이 비면 Spring이 먼저 400을 냅니다(`GlobalExceptionHandler.java:70`). 그래서 Service의 `body == null`은 실행되지 않습니다.

**판단**: 방어 코드로 두어도 해가 없습니다. 고치지 않아도 됩니다.

---

## 4. 수정 순서 제안

| 순서 | 항목 | 사용자 결정이 필요한 것 |
|---|---|---|
| ~~1~~ | ~~R1 기한 지난 요청·제안 500~~ | 완료 (A안, 사용자 결정 2026-12-29) |
| ~~2~~ | ~~R3 E-1 테스트 추가~~ | 완료 |
| ~~3~~ | ~~R10 주석, R2의 `synchronized` 제거~~ | 완료 |
| ~~4~~ | ~~R2 업무 수정 덮어쓰기, UNIQUE → 409~~ | 완료 (1A·2A) |
| 5 | ~~R6~~ 완료(3A), R8 미사용 필드 | R8은 `TaskService` 수정 허락 |
| 6 | R7, R11, R12, R4, R5 (~~R9~~ 완료) | R4·R5는 명세를 바꿀지 |

## 5. 관련 문서에 반영할 것 (이번에는 고치지 않음)
- `CLAUDE.md` "문서와 기준" 표에 이 문서(`docs/code-review.md`)를 넣을지 정해야 합니다.
- ~~R1 문서 반영~~: 완료(features F7-1, api-spec E-6·F-1·F-2, development-plan).
- R2에서 `@Version`으로 바꾸면 `development-plan.md` L1.5의 "Task.version은 @Version 대신" 문장을 고쳐야 합니다.
