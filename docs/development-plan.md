# 팀플랜 v1 개발 계획 (백엔드 중심)

기능·정책은 `features.md`, API는 `api-spec.md`, 테이블은 `erd.md`, 구조는 `architecture.md`, 코드 작성 규칙은 `CLAUDE.md` "개발 업무"를 따릅니다. 이 문서는 **무엇을 어떤 순서로 만드는지**만 정합니다.

## 현재 단계: L1.5 완료, 다음 단계 선택 전

- L1 완료: 업무 등록(E-1, 배정 제안 제외), 홈 목록(D-2), 화면 `/teams/{teamId}/home`(C1 표시 + C3 등록), CORS(`http://localhost:3000`)
- L2~L7 API와 화면은 L1.5보다 먼저 메모리 저장(ArrayList)으로 만들었습니다 (2026-12-28). 기존 코드는 추가만 허용했기 때문입니다.
  - API: E-2~E-8(E-1 `offerUserIds` 제외), F-1~F-7, D-1, D-3, D-5, D-6
  - 화면: C0 공통 틀(상단바·탭·배지·배너), C1 행 버튼·필터, C2 상세 패널, C3 수정, C4 요청함, C5 대시보드, C7 활동 기록, C8 팀원 표
  - 아직 없는 것: E-1 배정 제안(`createTask` 수정 허락 필요), 기한 처리 예약 작업(L8 이후), 투표·팀 운영 화면(L8~L10)
- L1.5 MySQL·JPA 연동 완료 (2026-12-28): L1~L7 저장소가 모두 JPA이고, 화면은 `teamplan_dev` 데이터를 씁니다.
- 인증 1차 (2026-12-29, 사용자 요청으로 앞당김): A-1 가입, A-2 로그인(Access 토큰만), A-5 내 정보
  - Spring Security JWT Resource Server(HS256), BCrypt, Bearer 헤더만, Stateless, CSRF 끔(T3), CORS 허용 헤더 `Content-Type`·`Authorization`
  - 공개 API는 가입·로그인뿐이고, 업무·화면 API도 Access 토큰이 있어야 호출됩니다.
  - 지금 사용자 = 검증된 토큰의 sub (2026-12-29). Controller 11개가 `@AuthenticationPrincipal Jwt`로 읽고, 팀 소속·역할 검사는 기존 `TeamPermission`·Service가 그대로 합니다. `teamplan.dev-user-id`는 없앴습니다.
  - 아직 없는 것: Refresh 토큰 쿠키(A-3·A-4), 이메일 인증(A-6·A-7), 비밀번호 재설정(A-8·A-9), `EMAIL_NOT_VERIFIED` 검사, 프론트엔드 A1·A2 화면과 `lib/api.js`의 토큰 헤더
- 프론트 인증 연결 (2026-12-29, 백엔드 코드 변경 없음)
  - 화면 A1 로그인(`/login`), A2 회원가입(`/signup`), A3 대기 안내(`/verify-email`), 상단바 [로그아웃]
  - Access 토큰은 `lib/api.js` 메모리에만 두고 모든 요청에 `Authorization: Bearer`를 붙입니다. 토큰이 없거나 401이면 A1로 가고, 로그인 뒤 원래 주소로 돌아옵니다.
  - 상태 변경 등 동작 뒤 재조회가 실패하면 기존 목록·상세를 유지하고 문구만 표시합니다.
  - 확인용 계정: `backend/db/05_set_dev_passwords.sql`(회원 1~7, 비밀번호 `teamplan2026`, 개발 DB에 직접 실행)
  - 로그인 유지 (2026-12-29): A-3 재발급·A-4 로그아웃을 명세대로 Refresh 토큰 HttpOnly 쿠키(14일, 교체 방식, 재사용 시 전체 무효)로 구현. `refresh_token` 테이블은 `backend/db/06_create_refresh_token.sql`
  - 남은 것: A-6·A-7 이메일 인증, A-8·A-9 비밀번호 재설정, B-1 팀 목록(B2), 403 `EMAIL_NOT_VERIFIED`, 만료 토큰 정리 예약 작업(L8 이후)
- B-2 마지막에 본 팀 저장 (2026-12-31, 에이전트 검증용으로 사용자가 고름)
  - `PUT /api/me/last-team`: `MeController`·`MeService`, `User.changeLastTeam`. 팀 확인은 `TeamPermission.requireActiveMember`를 다시 써서, 팀이 없거나 참여한 적 없으면 404, 팀 삭제·ACTIVE 아님은 410(api-spec 0-3)
  - 화면: `TeamContext`가 팀에 들어올 때마다(teamId가 바뀔 때) 부릅니다. 실패해도 따로 표시하지 않습니다. 같은 팀의 404·410은 D-1·D-6이 이미 보여 주기 때문입니다.
  - 테스트: `MeServiceTest`, `MeApiTest`. Postman `B. 팀 선택·생성` 폴더
- 다음: 남은 E-1 배정 제안과 L8 이후 단계 중 사용자가 고릅니다.

## 1. 순서를 정한 기준

- 인증(로그인·가입·이메일 인증)과 팀 생성·초대는 **맨 뒤**로 미루고, 그동안 임시 데이터로 대신합니다(2장) (사용자 결정 2026-12-28).
- 나머지는 `prd.md` 5장 순서를 따릅니다: 업무·담당 → 상태·기록 → 홈 → 대시보드 → 투표 → 팀 운영 → 팀장 교체 → 잠수.
- DB(MySQL·JPA)는 **L2 전에** 연동합니다. 이후 단계는 처음부터 JPA로 만들어 저장소를 다시 쓰지 않습니다 (사용자 결정 2026-12-28).
- 시간 기한이 걸린 처리(12시간 요청, 24시간 제안·투표)는 예약 작업을 처음 넣는 L8 이후에 모읍니다.

## 2. 인증 대신 쓰는 임시 데이터 (인증 단계 전까지)

| 설계 기능 | API | 임시로 대신하는 방법 |
|---|---|---|
| 가입·로그인·로그아웃·토큰·이메일 인증·비밀번호 재설정 (F1) | A-1~A-9 | A-1·A-2·A-5는 구현됨(2026-12-29). 지금 사용자는 토큰의 sub. 나머지(A-3·A-4·A-6~A-9)는 아직 없음. 테스트는 같은 서명 키로 만든 토큰이나 `test.login-user-id`(LoggedInMockMvc)로 사용자를 정함 |
| 내 정보 (상단바 이름·역할) | A-5 | L6의 D-6 팀 화면 응답으로 표시 |
| 내 팀 목록·팀 만들기·마지막 팀 (F2, F3) | B-1~B-3 | 가상 데이터의 팀 1~3. 화면 첫 주소는 팀 1. B-2(마지막 팀 저장)는 구현됨(2026-12-31) |
| 초대 링크·코드 참여 (F4) | C-1~C-6 | 가상 데이터에 팀원을 미리 등록 |
| 401, 403 `EMAIL_NOT_VERIFIED`, E3·E5 화면 | — | 검사하지 않음. 팀원 검사(404·410)와 권한(403 `FORBIDDEN`)은 처음부터 서버에서 함 |

## 3. 단계표

| 단계 | 기능 (features) | API | 화면 |
|---|---|---|---|
| **L1 ✅** | 업무 등록, 홈 목록 (F6-1, F9) | E-1(제안 제외), D-2 | C1 표시, C3 등록 |
| **L1.5** | MySQL·JPA 연동 | — | — |
| **L2** | 업무 상세·수정·삭제 (F6-2, F6-3) | E-2, E-3, E-4 | C2, C3 수정, C1 행 클릭 |
| **L3** | 담당 요청·승인·거절·취소, 자기 지정, 담당자 빼기 (F7-1~F7-4, F6-4) | F-1~F-6, E-5 | C1 ③ 버튼, C4, C2 |
| **L4** | 담당자별 상태, 활동 기록(업무) (F8, F12) | F-7, D-5 | C1 ② 상태 선택, C2, C7 |
| **L5** | 배정 제안 (F6-5) | E-1 `offerUserIds`, E-6, E-7, E-8 | C3 팀원 선택, C1 ①, C2 |
| **L6** | 배너·배지, 팀 화면, 홈 필터 (F9, F10) | D-1, D-6, D-2 `others` | C0, C1 필터·접힘 유지, C8 팀원 표 |
| **L7** | 대시보드 (F11) | D-3 | C5 |
| **L8** | 투표 엔진 + 예약 작업 (F13) | H-1~H-4 | C6 |
| **L9** | 팀 삭제·내보내기·나가기, 자동 배정·거부 (F14-1·2, F15) | G-1~G-3, G-6, G-7, F-8 | C8 ①⑤, C4 요청 접수, C1 [거부] |
| **L10** | 팀장 내보내기, 팀장 교체 (F14-3, F16) | G-4, G-5, I-1~I-5 | C6, C8 ③④ |
| **L11** | 잠수 처리, 활동 기록(팀 운영), 삭제 팀 정리 (F17, F18) | 예약 작업 | C7 |
| **L12 [선택]** | 칸반 등 (N1, N3) | D-4 | C9 |
| **이후** | 인증, 팀 선택·생성, 초대 (F1~F4) | A-1~A-9, B-1~B-3, C-1~C-6 | A1~A5, B1~B3, C8 ② |

api-spec 1장의 API 56개가 모두 위 표의 한 단계에 들어 있습니다.

## 4. 단계별 백엔드 작업

### 모든 단계에 공통
- 검사 순서: 팀원(`TeamPermission`, 404/410) → 권한 403 → 입력 400(`ValidationFailedException`) → 대상 상태 409(`ResponseStatusException`, reason = 오류 코드) → 저장. 오류 형식은 `GlobalExceptionHandler` 하나로 만듭니다.
- 시간 판정은 `KstClock`만, 응답 변환은 `TaskService.toTaskRow`·`toUserRef`를 재사용합니다.
- 기록 대상 동작은 `activity_log`에 남깁니다(features F12·F18).
- 409 코드는 쓰는 단계에서 `ErrorCode`에 추가합니다(api-spec 0-5 문구).
- 단계마다 MockMvc 테스트로 성공, 403, 400, 409를 확인합니다.

### L1.5 MySQL·JPA 연동 (완료 2026-12-28)
- 의존성: `spring-boot-starter-data-jpa`, `mysql-connector-j`
- 설정: `application.yaml`에 DB 접속(`teamplan_dev`, `serverTimezone=Asia/Seoul`), `ddl-auto=validate`, `sql.init.mode=never`, Hibernate `jdbc.time_zone=Asia/Seoul` (사용자 결정 2026-12-28). 비밀번호는 `.gitignore`에 있는 `application-local.yaml`에 두고 `spring.config.import`로 읽습니다. 예시 파일 `application-local.example.yaml`만 올립니다.
- 테이블과 가상 데이터: `backend/db`의 SQL(01 DB, 02 테이블, 03 개발용 데이터, 04 테스트 DB)로 만듭니다. 03에는 메모리 가상 데이터에 더해 담당 요청 3건, 배정 제안 1건, 이메일 미인증 회원 8이 있습니다.
- Entity 8개(`users`, `team`, `team_member`, `task`, `task_assignment`, `assign_offer`, `assign_request`, `activity_log`)
  - `@Entity`, `@Table`, `@Id` + `IDENTITY`, 상태 값 `@Enumerated(EnumType.STRING)`. 열 이름은 Spring 기본 규칙(camelCase → snake_case)으로 맞춥니다.
  - 다른 테이블을 가리키는 값은 `Long` ID 그대로 두고 `@ManyToOne`은 쓰지 않습니다.
  - ~~`Task.version`은 `@Version` 대신 수정 메서드가 1씩 올림~~ → erd 0-2대로 `task`·`task_assignment`·`assign_request`에 `@Version`을 붙였습니다 (사용자 결정 2026-12-29, 코드 리뷰 R2). 업무 행이 바뀔 때마다(내용 수정, 상태 재계산, 삭제) version이 올라갑니다. E-3은 받은 version을 비교하고, 동시에 바뀌면 409입니다.
  - `team.capacity`는 `@JdbcTypeCode(SqlTypes.TINYINT)`, `activity_log.detail`은 `@JdbcTypeCode(SqlTypes.JSON)`.
  - 생성 열 `active_flag`와 CHECK는 SQL에만 있고 엔티티에는 매핑하지 않습니다.
- Repository 8개: `JpaRepository<Entity, Long>` 인터페이스. 목록 메서드는 `...OrderByIdAsc`로 등록 순을 지킵니다. Service는 `findById(id).orElse(null)`로 기존 null → 404·410 검사를 그대로 씁니다.
- `@Transactional`(jakarta): 데이터를 바꾸는 Service 메서드 13개. `TaskService.createTask`는 `@Transactional`만 붙였고 본문은 그대로입니다 (사용자 결정 2026-12-28).
- 메모리 가상 데이터(`DevDataInitializer`)는 지웠습니다. 실제 DB 데이터를 씁니다.
- 테스트: `teamplan_test`(사용자 결정 2026-12-28). `application-test.yaml` + `@ActiveProfiles("test")`, 테스트마다 `@Sql`로 `src/test/resources/db/reset-test-data.sql`을 실행합니다. 이 파일은 DB 이름이 `teamplan_test`가 아니면 멈춥니다.
- ~~남은 일: 동시에 같은 요청이 들어와 DB UNIQUE 제약에 걸리면 500~~ → 해결 (사용자 결정 2026-12-29, 코드 리뷰 R2)
  - UNIQUE 위반은 저장하는 곳에서 키 이름(`DuplicateKey`)을 확인해 409(`DUPLICATE_PENDING`·`ALREADY_HANDLED`·`ALREADY_ASSIGNEE`)로 바꿉니다. 다른 DB 오류는 500 그대로입니다.
  - `@Version` 충돌은 `GlobalExceptionHandler`가 409(업무면 `VERSION_CONFLICT`, 그 밖은 `ALREADY_HANDLED`)로 바꿉니다.
  - 같은 업무에 담당 배정을 넣는 요청이 동시에 오면 MySQL 교착 상태(외래 키 검사 잠금 + 업무 상태 갱신)가 날 수 있어, 잠금 충돌도 409 `VERSION_CONFLICT`로 바꿉니다. 취소된 쪽은 저장된 것이 없습니다.
  - Service의 `synchronized`는 지웠습니다(커밋 전에 풀려 효과가 없었음). 확인: `ConcurrentTaskApiTest`

### L2 업무 상세·수정·삭제
- `TaskController`: GET·PATCH·DELETE `/api/teams/{teamId}/tasks/{taskId}`
- 상세 응답 DTO(`can.edit`, `can.delete` 등), 수정 요청 DTO(`version` 포함), `Task` 수정 메서드(내용 수정, 삭제 표시)
- 규칙: 수정은 팀장·등록자·담당자, 삭제는 팀장·등록자. `version`이 다르면 409 `VERSION_CONFLICT`. 삭제는 `deleted_at`만 채움, 삭제된 업무는 409 `TASK_DELETED`. 삭제하면 걸린 요청·제안을 함께 취소(L3·L5 테이블이 생기면 연결).

### L3 담당 요청·승인
- `AssignRequest` Entity·Repository, `AssignRequestService`, Controller, 요청함 `InboxViewService`(F-3), 업무 상태 계산 `TaskStatusCalculator`(erd 0-1)
- 규칙: 요청은 팀장 외 팀원, 대기 중 중복 409 `DUPLICATE_PENDING`, 이미 담당자면 409 `ALREADY_ASSIGNEE`. 취소는 본인·대기 중만. 승인하면 `task_assignment`(APPROVED)를 만들고 상태 재계산. 거절 사유 200자. 자기 지정(SELF). 담당자 빼기로 0명이 되면 `unassigned=true`.
- 홈 `UnassignedRow`의 `can`과 `myRequest`를 실제 값으로 채웁니다. 12시간 미처리 → 투표는 L8.

### L4 상태·활동 기록
- 담당자별 상태 변경 Service(F-7), `ActivityController`·조회 Service(D-5, `cursor`·`size`)
- 규칙: 본인 또는 팀장(대신 변경, 기록에는 실제로 바꾼 사람). 바꾼 뒤 업무 상태 재계산.

### L5 배정 제안
- `AssignOffer` Entity·Repository·Service·Controller, E-1에 `offerUserIds` 추가
- 규칙: 팀장만(팀원이 보내면 403), 대상은 본인이 아닌 ACTIVE 팀원, 중복은 합침, 기한 24시간, 만료 409 `EXPIRED`.
- `TaskService.createTask`를 고쳐야 하므로 **이 단계에서 사용자 허락을 받고** 진행합니다. 24시간 미응답 퇴출은 L9.

### L6 배너·배지, 팀 화면
- `SummaryService`(D-1), `TeamController`·팀 화면 조회 Service(D-6)
- 규칙: 배너 급한 순서와 최대 2줄(ui-spec 1-3), 탭 배지. D-6이 홈 필터의 팀원 목록과 상단바 이름·역할을 줍니다.

### L7 대시보드
- `DashboardViewService`(D-3): 진행률(완료 ÷ 임시 목록이 아닌 업무), 팀원별 현황, 마감 임박·지연, `member` 필터

### L8 투표 엔진 + 예약 작업
- `vote` 패키지(`Vote`, `VoteVoter`, `Ballot`, `VoteEngine`), `@EnableScheduling`, 투표 마감 스케줄러, 담당 요청 12시간 → 투표 전환
- 스케줄러는 기한이 지난 대상을 찾아 Service만 부릅니다(architecture 3-5).
- 12시간이 지난 PENDING 요청을 ESCALATED로 바꾸면, 지금 '대기 중'으로 보는 기한 지난 요청(2026-12-29 결정)이 자연스럽게 투표로 넘어갑니다. 그때 `AssignRequest.isPending()`을 쓰는 곳(다시 요청, 취소)이 명세 F-2 "투표로 넘어감 → 409"와 맞는지 다시 확인합니다. 처리할 때 상태를 다시 확인하고 `@Version`으로 두 번 처리를 막습니다.

### L9 팀 운영·자동 배정
- `teamrequest` 패키지, `MemberExitService`, 자동 배정 Service, 배정 제안 만료 스케줄러, 운영 요청 12시간 자동 접수
- 규칙: 가결되면 내보내기·팀 삭제(30일 보관), 나가거나 내보내지면 미완료 업무 자동 배정, 자동 배정 거부(F-8), 배정 제안 24시간 미응답 퇴출

### L10 팀장 교체
- `leader` 패키지(`LeaderKickRequest`, `LeaderElection`, `ElectionCandidate`, `ElectionNomination`), 지원 마감 스케줄러
- 규칙: 팀장 내보내기 24시간 과반, 지원 12시간, 지명 응답 12시간(Q8), 선출 투표는 H-2 재사용, 팀장 공백 처리(Q15)

### L11 잠수·팀 운영 기록
- `AbsenceService`, `LeaderAbsence`, 삭제 팀 30일 정리
- 규칙: 12시간 미처리 잠수 기록, 최근 14일 2회면 팀장 교체 시작. 팀장의 자기 지정은 '다시 활동'으로 봅니다(Q14).

### 이후: 인증·팀 생성·초대
- `auth`(JWT, 토큰 테이블), 팀 생성·초대·참여. `teamplan.dev-user-id`를 없애고 401 검사를 붙이는 것은 끝났고(2026-12-29), 403 `EMAIL_NOT_VERIFIED` 검사가 남았습니다.
- JWT 라이브러리 등 새 의존성은 그때 승인을 받습니다. 쿠키와 CORS credentials는 architecture `[확인 필요 T4]`와 함께 정합니다.

## 5. 결정 기록

| 날짜 | 결정 | 내용 |
|---|---|---|
| 2026-12-24 | L1 범위 (사용자 결정) | 업무 등록(배정 제안 제외)과 홈 목록, ArrayList 저장 |
| 2026-12-28 | API 연결 방식 (사용자 결정) | `NEXT_PUBLIC_API_BASE_URL` + CORS, 허용 출처 `http://localhost:3000` (architecture 8-2, T4) |
| 2026-12-28 | 인증 후순위 (사용자 결정) | 인증·팀 생성·초대는 L12 뒤. 그동안 2장의 임시 데이터 |
| 2026-12-28 | DB 연동 시점 (사용자 결정) | L2 전(L1.5). `createTask`에 `@Transactional` 추가 허락 |
| 2026-12-28 | `createTask` 수정 (사용자 결정) | 사용자 허락 없이 고치지 않음. L1.5 `@Transactional`은 허락됨, L5 배정 제안 확장은 그 단계에서 허락받음 |
| 2026-12-28 | 미결 질문 Q5·Q6·Q12·Q13·Q14 (AI 판단, 사용자 위임) | ui-spec 9-1에 반영 |
| 2026-12-28 | L2~L7 백엔드 (사용자 결정) | 기존 코드는 추가만 허용(삭제·변경 금지). 그래서 DB 연동 전에 메모리 저장으로 만듦 |
| 2026-12-28 | CORS 메서드 (사용자 결정) | `GET`, `POST`에 `PATCH`, `DELETE` 추가 (architecture 8-2) |
| 2026-12-29 | 인증 1차 (사용자 결정) | 가입·로그인을 먼저 구현. Spring Security Resource Server + `JwtEncoder`·`JwtDecoder`(HS256), BCrypt, Bearer 헤더 기반 Stateless, 쿠키 인증 없음, 공개 API만 허용. 서명 키는 실습용으로 `application.yaml`에 둠 |
| 2026-12-29 | 지금 사용자 교체 (사용자 결정) | Controller 11개의 `devUserId`를 JWT sub로 교체, `teamplan.dev-user-id` 삭제. Service 로직은 그대로 |
| 2026-12-29 | 프론트 인증 연결 (사용자 결정) | 백엔드 작업 없이 A1·A2·A3 화면과 메모리 토큰·Bearer 헤더 연결. 확인용으로 가상 회원 1~7에 실습용 비밀번호 SQL 추가 |
| 2026-12-29 | 로그인 유지 방식 (사용자 결정) | 명세대로 Refresh 토큰 HttpOnly 쿠키. 쿠키는 `/api/auth` 재발급·로그아웃에만 쓰고 API 인증은 Bearer. CORS credentials 허용, API 주소 `localhost:8080` (architecture T4) |
| 2026-12-29 | 기한 지난 요청·제안 (사용자 결정, 코드 리뷰 R1 A안) | 12시간(요청)·24시간(제안)이 지났지만 예약 작업(L8·L9) 전이라 PENDING으로 남은 건은 '대기 중'으로 봄. 다시 요청·제안은 409 `DUPLICATE_PENDING`, 요청자는 취소 후 다시 요청, 업무 삭제 때 함께 취소. 팀장의 승인·거절과 받은 사람의 수락·거절은 기한 안일 때만. 전에는 DB 제약에 걸려 500이었음 |
| 2026-12-29 | 동시 요청 보호 (사용자 결정, 코드 리뷰 R2 1A·2A) | erd 0-2대로 `@Version`(task, task_assignment, assign_request). UNIQUE 위반은 저장하는 곳에서 알맞은 409로, 잠금 충돌은 409 `VERSION_CONFLICT`. `synchronized` 제거 |
| 2026-12-29 | 입력 검증 정리 (사용자 결정, 코드 리뷰 R6 3A) | `createTask` 수정 허락. 공백 제거·글자 수는 `common/service/TextInput`, 업무 제목·설명·마감일 검증은 `TaskService.checkTitle`·`checkDescription`·`checkDueDate`로 모아 등록·수정이 함께 씀 |
| 2026-12-29 | 의존성 정리 (사용자 결정, 코드 리뷰 R9 4A) | 쓰지 않는 `spring-boot-starter-validation`, `-validation-test` 제거. 입력 검증은 Service에서 함 |
| 2026-12-31 | B-2 먼저 구현 (사용자 결정) | 에이전트(backend·test·frontend·code-reviewer) 검증용으로 B-2만 인증 단계보다 앞당김. B-1 팀 목록은 투표(L8) 수가 `pendingCount`에 들어가서 아직 미룸 |
| 2026-12-28 | L2~L7 프론트엔드 (사용자 결정) | 기존 프론트 파일 수정 허용. 디자인(CSS 클래스·구조)은 유지. 공통 틀은 `app/teams/[teamId]/layout.js`, 투표·칸반 탭은 해당 단계까지 숨김 |
