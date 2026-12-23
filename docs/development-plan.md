# 팀플랜 v1 개발 작업 계획

> 이 문서는 지금까지의 설계 문서와 프로토타입을 바탕으로 **실제 개발을 어떤 순서로, 어떤 단위로 할지**를 정리한 계획입니다.
> 새 기능이나 정책을 만들지 않습니다. 규칙은 `docs/features.md`, 범위·순서는 `docs/prd.md`(5장 구현 순서), 화면은 `docs/ui-spec.md`, 모양은 `docs/design-guide.md`, 구조는 `docs/architecture.md`, 테이블은 `docs/erd.md`, API는 `docs/api-spec.md`가 기준입니다.
> 아직 `frontend/`, `backend/` 프로젝트는 만들지 않았습니다. 이 계획을 승인하면 W0부터 시작합니다.
> 작성 2026-12-23. 문서 검토(2026-12-23)에서 나온 문제와 미결 결정은 2장 "결정 관문"에 모았습니다.

---

## 0. 이 문서를 읽는 법

- **작업 카드**(4장): 작업 하나가 카드 하나입니다. 카드마다 `범위 / 참고 문서 / 코드 영역 / 먼저 끝낼 작업 / 완료 확인`이 있습니다. 카드 하나는 커밋·PR 하나 크기를 목표로 합니다.
- **단계(W0~W12)**: 카드를 묶은 단위입니다. 단계마다 끝에 **확인 지점(M)**이 있어서, 거기까지 만든 것을 실제로 돌려 볼 수 있습니다.
- **결정 관문(G)**: 사람이 정하기 전에는 시작하면 안 되는 카드 앞에 붙습니다. 관문이 열리지 않았으면 그 카드는 건너뛰고 다음 단계의 독립된 카드를 먼저 합니다.
- **AI에게 맡길 때**: 카드 하나를 6장 템플릿에 넣어 그대로 전달하면 됩니다.

| 표시 | 뜻 |
|---|---|
| `[확인 필요 Qn]` / `[확인 필요 T11]` | 기존 문서의 미결 항목(ui-spec 9-1, architecture 9장) |
| `[결정 Dn]` | 2026-12-23 문서 검토에서 새로 나온, 사람이 정해야 할 항목(2-2) |
| `[문서 수정 Rn]` | 정책 변경 없이 문서끼리 맞추면 되는 항목(2-3) |
| (제안) | 이 계획에서 처음 제안하는 개발 방식입니다. 정책이 아니며 바꿀 수 있습니다 |

---

## 1. 프로젝트 디렉터리 구성 (제안)

기존 `docs/`, `prototype/`, `design-captures/`, `CLAUDE.md`는 **그대로 둡니다**. 프로토타입은 화면 참고용으로 계속 유지하고 고치지 않습니다(고쳐야 할 내용은 2-3에서 따로 처리).

```
team-project-manager/
├─ CLAUDE.md                 (기존)
├─ docs/                     (기존) 기획·디자인·설계 문서 + 이 계획
├─ prototype/                (기존) index.html, styles.css — 화면 참고용, 수정하지 않음
├─ design-captures/          (기존) 참고 화면
├─ .gitignore                (새로) node_modules, build, .env.local, application-local.yml 등
├─ backend/                  Spring Boot (Java 17+, Gradle)
│  ├─ build.gradle, settings.gradle, gradlew
│  ├─ http/                  API 수동 확인용 요청 모음(.http). 단계별 파일 (제안)
│  └─ src/
│     ├─ main/java/com/teamplan/
│     │  ├─ TeamplanApplication.java
│     │  ├─ common/          error(ErrorCode, ApiException, GlobalExceptionHandler),
│     │  │                   security(SecurityConfig, JwtFilter, LoginUser),
│     │  │                   time(KstClock), permission(TeamPermission, TeamAccessChecker),
│     │  │                   mail(MailSender), web(공통 DTO: UserRef, Due, TaskRow)
│     │  ├─ auth/            F1   controller · service · repository · dto · entity
│     │  ├─ team/            F2~F4, F15-1
│     │  ├─ task/            F6~F8, F15-2·3 (TaskStatusCalculator, AutoAssignService, MemberExitService)
│     │  ├─ teamrequest/     F14-1·2
│     │  ├─ vote/            F13 (VoteEngine)
│     │  ├─ leader/          F14-3, F16, F17
│     │  ├─ activity/        F12, F18 (ActivityLogService)
│     │  ├─ view/            홈·대시보드·칸반·요청함·배너 조회 (F7-2, F9~F11, N1)
│     │  └─ scheduler/       예약 작업 (features 0-2)
│     ├─ main/resources/
│     │  ├─ application.yml
│     │  ├─ application-local.example.yml   (커밋)
│     │  └─ application-local.yml           (커밋하지 않음)
│     └─ test/java/com/teamplan/            main과 같은 패키지 구조
└─ frontend/                 Next.js (App Router, TypeScript)
   ├─ package.json, next.config.(js|ts)      /api/* → BACKEND_URL 프록시(architecture 8-2)
   ├─ .env.example                           (커밋) / .env.local (커밋하지 않음)
   ├─ app/
   │  ├─ (auth)/login, signup, verify, password/forgot, password/reset   A1~A5
   │  ├─ invite/[token]                                                  B1
   │  ├─ teams/ , teams/new                                              B2, B3
   │  └─ teams/[teamId]/layout.tsx + home, dashboard, votes, log, team, inbox, kanban   C0~C9
   ├─ components/
   │  ├─ ui/        Button, Pill, Badge, Banner, GroupTable, GroupHeader, ConfirmDialog, EmptyState …
   │  ├─ task/      TaskDetailPanel(C2), TaskFormModal(C3), TaskRow
   │  ├─ vote/      VoteCard, ElectionCard
   │  └─ team/      MemberTable, InviteBox …
   ├─ lib/          api.ts(토큰·재발급·오류 변환), time.ts(카운트다운), session.ts(sessionStorage)
   ├─ types/        api-spec 응답 타입
   └─ styles/       prototype/styles.css에서 옮긴 CSS. 변수 이름은 design-guide 10장 그대로
```

- 백엔드 패키지 이름과 안쪽 계층(`controller / service / repository / dto / entity`)은 architecture 2-3, 3장을 따릅니다.
- 프론트엔드 폴더는 architecture 2-2를 따르고, `components/vote`, `components/team`, `lib/session.ts`만 (제안)으로 더했습니다.
- 프로토타입 전용 요소(`.wf-note`, `.examples`, `.proto-nav`, `.screen-label`)는 `styles/`로 옮기지 않습니다.

---

## 2. 시작 전 결정 관문

### 2-1. 관문 요약

| 관문 | 열려야 시작할 수 있는 단계 | 필요한 결정·수정 |
|---|---|---|
| **G0** | W0 (전체 시작) | 이 계획 승인 + R1(삭제된 업무 제외) + R2(예약 작업 목록) |
| **G1** | W1의 화면 카드(F 접두) | `[확인 필요 Q6]` 기준 기기, `[확인 필요 Q5]` 버튼 숨김·비활성 |
| **G2** | W3-4 자기 지정 | `[확인 필요 Q13]` 자기 지정 기록 여부 (정해지기 전에는 "기록하지 않음"으로 구현해도 됨, features F7-4) |
| **G3** | W5 배너·배지 색 | `[확인 필요 Q12]` 남은 시간 색 기준 (정해지기 전에는 3·6시간 기본값으로 구현, 상수 한 곳) |
| **G4** | W6 대시보드 | R3(필터 범위 — features 기준으로 맞춤) |
| **G5** | W7 투표 엔진 | `[결정 D1]` `[결정 D2]` `[결정 D3]`, prd 7-3(알림 v1 포함 여부) |
| **G6** | W9 팀장 교체 | `[결정 D4]` |
| **G7** | W10 잠수 처리 | `[결정 D1]`, `[확인 필요 Q14]` |
| **G8** | W12 배포 준비 | `[확인 필요 T11]` |

> 1~6단계(W0~W6)는 G0·G1만 열리면 대부분 진행할 수 있습니다. prd 5장의 "핵심 흐름이 먼저 완성되면 실제 팀에서 써 볼 수 있다"와 같은 순서입니다.

### 2-2. 사람이 정해야 할 것 (정책)

| # | 질문 | 근거(충돌하는 곳) | 영향 |
|---|---|---|---|
| D1 | 잠수 2회로 시작된 팀장 교체(ABSENCE) 동안, 기존 팀장은 팀장 권한을 유지하나요? 그리고 잠수 때문에 열린 투표가 재투표까지 동률이면 누가 정하나요? | features F16-2·F17-2·F13은 "팀장이 없는 경우"로 보고 "요청자 의견 / 먼저 지원한 후보"로 정함. erd B1·D3·D6과 api H-4는 `leader_user_id`가 남아 있어 그 팀장이 지명·최종 결정을 함 | `team.leader_user_id` 처리, `VoteEngine` 최종 결정, `LeaderElectionService` 지명 단계 |
| D2 | 팀원 투표로 넘어간 담당 요청(ESCALATED)은 투표 뒤 어떤 상태가 되나요? 투표 중 같은 사람이 다시 요청할 수 있나요? 투표 중 요청자가 나가면 투표는 어떻게 되나요? | erd C4의 UNIQUE가 PENDING만 막음, 투표 뒤 상태 없음, 나간 사람 처리(erd 3장)가 PENDING만 취소 | `assign_request.status` 값, UNIQUE 조건, `MemberExitService` |
| D3 | 재투표까지 동률이라 팀장의 최종 결정(DECIDING)을 기다리는 투표에 기한이 있나요? 지나면 어떻게 되나요? | erd D3 마감 시간 표, features 0-2에 없음. `vote.deadline`은 필수 열 | `VoteEngine`, 예약 작업 |
| D4 | 팀장 교체가 진행 중일 때 팀장 내보내기가 과반이 되거나 잠수가 2회가 되면 어떻게 하나요? (진행 중인 교체는 팀마다 1개, erd D6) | api G-4, erd D9 | `LeaderKickService`, `AbsenceService` |
| prd 7-3 | "배정 제안"과 "투표 시작" 이메일 알림을 v1에 넣나요? | prd 7-3 "다시 검토" | 넣으면 범위 변경(prd·features 먼저 수정). 넣지 않으면 계획 변경 없음 |

- 결정되면 features.md에 `(사용자 결정 YYYY-MM-DD)`로 반영하고, erd·api-spec·ui-spec을 같이 맞춘 뒤 해당 카드를 시작합니다(CLAUDE.md 공통 규칙).
- D1~D4는 ui-spec 9-1에 Q 번호로 올려 관리하기를 권합니다.

### 2-3. 문서끼리 맞추면 되는 것 (정책 변경 없음)

| # | 내용 | 고칠 곳 | 관련 카드 |
|---|---|---|---|
| R1 | 업무량·팀원별 현황·자동 배정·미리 보기 숫자에서 **삭제된 업무(`task.deleted_at IS NOT NULL`)의 배정을 뺌**. features F6-3 "모든 화면에서 사라짐"과 맞춤. 기여도(완료 건수)는 유지 | erd C2 "계산에 쓰는 기준", erd 3장 나간 사람 처리, api D-3·D-6·G-6 | B3-1, B6-1, B8-3 |
| R2 | 예약 작업 목록에 "지명 12시간 만료"를 추가 | architecture 3-5 | B9-3 |
| R3 | 대시보드 한 명 필터는 현황·마감 임박·지연만 바꾸고 요약(진행률)은 팀 전체 유지 | api D-3 `member` 설명 | B6-1 |
| R4 | 동률 재확인 카드의 집계 표시와 위치(`myTurn`) | 프로토타입 C6 ↔ api H-1 (api 기준) | F7-1 |
| R5 | 프로토타입에 반영되지 않은 결정: Q3(끝난 투표 7일 그룹), Q4(여러 명 제안), 정유나 행 상태 중복 | 프로토타입(구현할 때는 ui-spec·api 기준으로 만들고, 프로토타입은 별도 작업으로 고침) | F7-1, F3-2 |
| R6 | architecture 9장의 결정된 Q 목록, 5-4 색 계산 위치(api D-1은 서버 계산), `can*` 이름을 api-spec에 맞춤 | architecture | — |

---

## 3. 단계와 의존 관계

### 3-1. 단계 순서

| 단계 | 내용 | prd 5장 | 확인 지점 |
|---|---|---|---|
| W0 | 저장소 골격, 공통 기반 | — | M0 화면 → 프록시 → API → DB 연결 |
| W1 | F1 계정 | 1 | M1 가입 → 인증 메일 → 로그인 → 로그아웃 |
| W2 | F3·F4·F5·F2 팀, 초대, 권한, 팀 선택 | 2 | M2 팀을 만들고 다른 계정이 링크·코드로 참여 |
| W3 | F6·F7 업무, 임시 목록, 담당 요청·승인, 배정 제안, 자기 지정 | 3 | M3 업무 등록 → 요청 → 승인으로 담당자 지정 |
| W4 | F8·F12 담당자별 상태, 활동 기록 | 4 | M4 상태 변경이 업무 상태와 기록에 반영 |
| W5 | F9·F10 홈, 필터, 배너·배지 | 5 | M5 홈 한 화면에서 매일 하는 일 처리 |
| W6 | F11 대시보드 | 6 | **M6 핵심 흐름 완성 — 실제 팀에서 써 볼 수 있음** |
| W7 | F13 투표 엔진 + 예약 작업 기반 | 7 | M7 시계를 당겨 투표 마감·동률 단계 확인 |
| W8 | F14-1·2, F15, F6-5 만료 | 8 | M8 팀원 내보내기 → 자동 배정 → 거부 |
| W9 | F16, F14-3, 팀장 공백 | 9 | M9 팀장 내보내기 → 공백 → 지원 → 확정 |
| W10 | F17, F18 점검 | 10 | M10 팀장이 응답하지 않아도 요청이 처리됨 |
| W11 | N1 칸반, N3, 마무리 | 11 | M11 선택 기능과 예외 화면 전체 점검 |
| W12 | 통합 시나리오, 배포 준비 | — | M12 출시 판단 |

### 3-2. 의존 관계

```
W0 골격·공통
 └▶ W1 계정(F1)
     └▶ W2 팀·초대·권한(F2~F5) ── activity_log 기반(B2-1)
         └▶ W3 업무·담당(F6, F7) ── TaskStatusCalculator(B3-1)
             ├▶ W4 상태·기록(F8, F12)
             │   ├▶ W5 홈·필터·배너(F9, F10)
             │   └▶ W6 대시보드(F11)            ← M6: 핵심 흐름 완성
             └──────────────┐
  [G5] W7 투표 엔진(F13) ◀──┘  (W4의 활동 기록 필요)
         └▶ W8 팀 삭제·내보내기·자동 배정(F14-1·2, F15, F6-5 만료)
              └▶ [G6] W9 팀장 교체·팀장 내보내기·공백(F16, F14-3)
                   └▶ [G7] W10 잠수(F17), 기록 점검(F18)
                        └▶ W11 칸반(N1)·N3·마무리 ─▶ [G8] W12 배포 준비
```

- **백엔드 카드(B)와 화면 카드(F)는 나눴습니다.** 같은 단계 안에서 B 카드가 먼저이고, F 카드는 그 API가 끝난 뒤 시작합니다. 화면 작업은 api-spec의 예시 JSON으로 먼저 만들 수도 있습니다(목 데이터).
- W7은 W4 이후라면 W5·W6과 동시에 진행할 수 있습니다. 혼자 개발한다면 prd 순서(W5 → W6 → W7)를 권합니다.
- **임시로 미뤄 둔 동작**: W3에서 만든 배정 제안은 W8 전까지 24시간이 지나도 만료되지 않고, 팀장이 처리하지 않은 요청은 W10 전까지 투표로 넘어가지 않습니다. 해당 단계에서 예약 작업을 붙입니다.

---

## 4. 작업 카드

카드 ID: `B`=백엔드, `F`=프론트엔드, 숫자=단계. "완료 확인"은 모두 통과해야 끝난 것으로 봅니다.

### W0. 저장소 골격과 공통 기반

#### B0-1 백엔드 프로젝트 생성
- **범위**: Spring Boot(Java 17+, Gradle) 프로젝트, 의존성(Web, Validation, Data JPA, Security, Mail, MySQL 드라이버, 테스트), `application.yml`·`application-local.example.yml`, KST 설정(JVM·JDBC·Hibernate), `ddl-auto=update`, 상태 확인 API(`GET /api/health`) (제안)
- **참고**: architecture 2-3, 8-1, 8-3, 9장 T8·T9
- **코드 영역**: `backend/`, `common/`
- **먼저**: G0
- **완료 확인**: `./gradlew bootRun`(local)으로 시작되고 `teamplan` DB에 연결됨 / `curl localhost:8080/api/health` 200 / 비밀값 파일이 git에 올라가지 않음(`git status`)

#### B0-2 공통 오류·시간·보안 골격
- **범위**: `ErrorCode`(api 0-5 전체), `ApiException`, `@RestControllerAdvice`(api 0-4 형식, `fieldErrors`·`retryAfter`), `@Valid` 오류 변환과 앞뒤 공백 정리(api 0-6), `KstClock`(테스트에서 시각을 바꿀 수 있는 `Clock` 주입, D-n·`dueLevel` 계산), 응답 `serverTime` 규칙, Security 설정 골격(CSRF 끔, 세션 없음, `/api/auth/**` 일부 허용)
- **참고**: api 0-1, 0-4, 0-5, 0-6, 0-7(Due), architecture 3-3, 5-3, 5-4, features 0-2, 0-5
- **코드 영역**: `common/error`, `common/time`, `common/security`, `common/web`
- **먼저**: B0-1
- **완료 확인**: 단위 테스트 — `KstClock`의 D-4/D-3/D-1/D-0/지연 경계(마감일 23:59, 날짜 단위), 공백만 있는 입력이 `REQUIRED`가 되는지 / 일부러 던진 예외가 api 0-4 형식 JSON으로 나옴

#### F0-1 프론트엔드 프로젝트 생성과 공통 기반
- **범위**: Next.js(App Router, TS), `next.config` rewrites(`/api/*` → `BACKEND_URL`), `.env.example`, `styles/`로 `prototype/styles.css` 옮기기(변수 이름 유지, 프로토타입 전용 요소 제외), `lib/api.ts`(Access 토큰을 메모리에, 401이면 refresh 한 번, 오류를 E1~E7로 변환), `lib/time.ts`(serverTime 기준 카운트다운), `lib/session.ts`(sessionStorage), `components/ui` 기본 요소(버튼, 알약, 배지, 배너, 그룹 표, 그룹 머리, 확인 창, 빈 상태)
- **참고**: architecture 2-2, 5-4, 7장, 8-2, design-guide 5장·10장, ui-spec 1장, 6장
- **코드 영역**: `frontend/`
- **먼저**: B0-1(프록시 확인용), G1(Q5·Q6은 공통 요소의 동작에 영향)
- **완료 확인**: `npm run dev` 후 브라우저 `localhost:3000/api/health`가 백엔드 응답을 돌려줌(**M0**) / 공통 요소 확인 페이지를 headless Chrome으로 찍어 프로토타입과 색·글자 크기·간격이 같음 / `lib/time.ts` 단위 테스트

---

### W1. F1 계정

#### B1-1 회원·가입·이메일 인증
- **범위**: `users`, `email_verification_token` Entity / A-1 가입, A-6 인증, A-7 재발송(1분·하루 5번) / 메일 발송(`JavaMailSender`, 커밋 뒤 발송) / `pending_invite` 테이블만 만들고 자동 참여는 B2-3에서 연결
- **참고**: features F1-1, F1-3, api A-1, A-6, A-7, erd A1, A3, A5, architecture T7
- **코드 영역**: `auth/`, `common/mail`
- **먼저**: B0-2
- **완료 확인**: 통합 테스트 — 중복 이메일 409 `EMAIL_TAKEN`, 비밀번호 BCrypt 저장, 만료·재사용 토큰 오류, 재발송 429 / 실제 메일함(개발용 Gmail)에서 링크를 눌러 인증됨

#### B1-2 로그인·토큰·로그아웃·내 정보
- **범위**: `refresh_token` Entity / A-2 로그인(5번 실패 → 10분 잠금), A-3 재발급(교체 방식, 재사용 감지 시 전체 무효), A-4 로그아웃, A-5 내 정보 / JWT 필터, `LoginUser` 주입, 인증 회원 검사(`EMAIL_NOT_VERIFIED`)
- **참고**: features F1-2, api 0-2, A-2~A-5, erd A2, architecture 6-1, T1~T3
- **코드 영역**: `auth/`, `common/security`
- **먼저**: B1-1
- **완료 확인**: 통합 테스트 — 잠금과 `retryAfter`, 쿠키 속성(HttpOnly·SameSite=Strict·Path=/api/auth), 교체된 refresh 재사용 시 401·전체 무효, 로그아웃 뒤 refresh 401, 미인증 계정의 인증 회원 API 403

#### B1-3 비밀번호 재설정
- **범위**: `password_reset_token` / A-8(가입 여부와 관계없이 같은 응답), A-9(사용 처리 + 비밀번호 변경 + refresh 전체 무효, 한 트랜잭션)
- **참고**: features F1-4, api A-8, A-9, erd A4
- **코드 영역**: `auth/`
- **먼저**: B1-2
- **완료 확인**: 통합 테스트 — 없는 이메일도 202 같은 본문, 1시간 만료, 같은 링크 두 번 불가, 재설정 뒤 이전 비밀번호 로그인 401·이전 refresh 401

#### F1-1 계정 화면 A1~A5
- **범위**: A1~A5 화면과 예외 상태, 접속 직후 화면 결정(A-5 → A3 / C1 / B2), E3·E5 이동
- **참고**: ui-spec A1~A5, 3-1, 6장 E3·E5, api A-1~A-9, 프로토타입 `#login` 등 해당 화면
- **코드 영역**: `frontend/app/(auth)/`
- **먼저**: B1-1~B1-3, F0-1
- **완료 확인**: **M1** — 브라우저에서 가입 → 메일 링크 → 인증 완료 → 로그인 → 새로 고침해도 로그인 유지 → 로그아웃 / 잠금·재발송 제한 문구 표시 / 화면별 headless Chrome 스크린샷을 프로토타입과 비교

---

### W2. F3·F4·F5·F2 팀, 초대, 권한, 팀 선택

#### B2-1 팀 Entity, 팀 공통 검사, 활동 기록 기반
- **범위**: `team`, `team_member`, `invite`, `activity_log` Entity(활동 기록은 `@Immutable`, 추가만) / `TeamAccessChecker`로 api 0-3 검사 순서(401 → 403 미인증 → 404 → 410 → 403 권한 → 400 → 409) / `TeamPermission`(팀장은 `team.leader_user_id`로만 판단) / `ActivityLogService.record()` / `UserRef.left` 계산
- **참고**: api 0-3, 0-7, erd B1~B3, E1, features 0-1, 0-3, F5, architecture 3-3
- **코드 영역**: `team/`, `activity/`, `common/permission`
- **먼저**: B1-2
- **완료 확인**: 단위·통합 테스트 — 검사 순서별 응답 코드(참여한 적 없는 팀 404, 나간 팀 410 사유 없음), 활동 기록 Entity에 수정 메서드가 없음

#### B2-2 팀 만들기, 내 팀 목록, 마지막에 본 팀
- **범위**: B-3(팀 + 팀장 team_member + invite + 과제 `task` 행 + TASK_CREATED 기록, 한 트랜잭션). 이 카드에서 `task` Entity를 열 정의만 먼저 만듦 / B-1(응답 필요 수는 우선 0, W5에서 채움), B-2, A-5의 `lastTeamId`·`lastTeamLost`
- **참고**: features F2, F3, api B-1~B-3, A-5, erd B1, C1
- **코드 영역**: `team/`, `task/entity`
- **먼저**: B2-1
- **완료 확인**: 통합 테스트 — 미인증 403, 정원 2~10 밖 400, 과거 마감일 400(`assignments[0].dueDate`), 과제가 `unassigned=TRUE`로 생성, 만든 사람이 LEADER

#### B2-3 초대와 참여
- **범위**: C-1~C-6 / 참여 검사 순서(초대 유효 → 정원(team 행 잠금) → 이미 팀원 → 팀 삭제 → 다시 참여 가능 여부) / 다시 참여는 같은 행 갱신 / MEMBER_JOINED 기록 / A-6 인증 뒤 `pending_invite` 자동 참여 연결 / 가입·로그인 직후 pending_invite 저장 / 팀장이 없는 동안의 C-4 권한(Q9)
- **참고**: features F4-1~F4-3, api C-1~C-6, A-6, erd B2, B3, A5
- **코드 영역**: `team/`, `auth/`(자동 참여 연결)
- **먼저**: B2-2
- **완료 확인**: 통합 테스트 — 정원 경계에서 동시 참여 2건 중 1건만 성공, 재발급 뒤 이전 링크·코드 404, 유효기간 변경 시 바꾼 시점부터 계산, 미인증 참여 시 403 + `pendingInviteSaved`, 인증하면 자동 참여, `rejoin_blocked` 409

#### F2-1 팀 선택·생성·참여 화면, 팀 공통 틀
- **범위**: B1, B2, B3 / C0 골격(상단바, 팀 전환, 탭; 배너·배지는 W5) / C8 ② 초대 영역 / E1·E4 처리(410 → B2 문구)
- **참고**: ui-spec B1~B3, C0, C8 ②, 1-1, 1-3 ③ 닫기 확인, api B-1~B-3, C-1~C-6, 프로토타입 해당 화면
- **코드 영역**: `frontend/app/invite`, `app/teams`, `app/teams/[teamId]/layout.tsx`, `app/teams/[teamId]/team`
- **먼저**: B2-1~B2-3, F1-1
- **완료 확인**: **M2** — 계정 A가 팀을 만들고 초대 링크를 복사, 계정 B(비로그인)가 링크 → 가입 → 인증 → 자동 참여 → 그 팀 C1 / 코드로도 참여됨 / 정원 초과·재발급 전 링크 문구

---

### W3. F6·F7 업무와 담당

#### B3-1 담당 배정과 업무 상태 계산
- **범위**: `task_assignment` Entity(생성 열 `active_flag`, CHECK) / `TaskStatusCalculator`(유일하게 `task.status`·`unassigned`를 바꿈) / 업무량·기여도 계산 함수(R1 반영: 삭제된 업무 제외)
- **참고**: features F8 완료 기준, erd C1, C2, 0-2(생성 열), architecture 3-3
- **코드 영역**: `task/`
- **먼저**: B2-2, G0(R1)
- **완료 확인**: 단위 테스트 — F8의 계산 규칙 4가지(배정 0건 → 임시 목록, 전원 할 일, 하나라도 진행 중·완료, 전원 완료) / DB 테스트 — 같은 업무·사람의 진행 중 배정 2건이 UNIQUE로 막힘

#### B3-2 업무 등록·상세·수정·삭제
- **범위**: E-1(제안 없이), E-2, E-3(`version`, 지난 마감일 유지 허용), E-4(대기 중 요청·제안 취소, 기록 없음), `TaskRow`·`Due` 응답 / 권한: 수정은 팀장·등록자·담당자, 삭제는 팀장·등록자
- **참고**: features F6-1~F6-3, api E-1~E-4, erd C1
- **코드 영역**: `task/`
- **먼저**: B3-1
- **완료 확인**: 통합 테스트 — 권한표대로 403, 동시 수정 409 `VERSION_CONFLICT`, 삭제된 업무 409 `TASK_DELETED`, 삭제 뒤 진행률 계산에서 빠짐

#### B3-3 담당 요청·취소·요청함·승인·거절
- **범위**: `assign_request` / F-1(팀장 403, 공동 담당 요청 허용, 거절 뒤 바로 재요청), F-2, F-3(이 단계는 담당 요청만, 팀 요청은 W8에서 합침), F-4, F-5(사유 200자) / `myRequest`(가장 최근 요청이 REJECTED일 때만 사유) / 활동 기록 없음 / 팀장이 없는 동안의 처리(Q15)는 B9-2에서
- **참고**: features F7-1~F7-3, api F-1~F-5, D-2 MyRequest, erd C4, architecture 3-2
- **코드 영역**: `task/`, `view/`(InboxViewService)
- **먼저**: B3-2
- **완료 확인**: 통합 테스트 — 중복 요청 409, 승인과 취소가 동시에 오면 한쪽만 성공(409 `ALREADY_HANDLED`), 승인 시 '할 일'·임시 목록에서 빠짐, 같은 업무에 여러 명 승인(공동 담당)

#### B3-4 팀장의 자기 지정, 배정 제안, 담당자 빼기
- **범위**: F-6(`source='SELF'`, 기록은 Q13 결정 전까지 남기지 않음) / `assign_offer`, E-1 `offerUserIds`, E-6(여러 명, 전부 성공 또는 전부 실패), E-7, E-8 / E-5(0명이면 임시 목록) / 제안 만료(퇴출)는 B8-3
- **참고**: features F6-4, F6-5, F7-4, api E-1, E-5~E-8, F-6, erd C3
- **코드 영역**: `task/`
- **먼저**: B3-3, G2(자기 지정 기록만 해당)
- **완료 확인**: 통합 테스트 — 제안 대상에 이미 담당자가 섞이면 전체 409, 수락 전에는 담당자가 아님, 수락 뒤 '할 일', 담당자 빼기 후 0명이면 `unassigned=true`

#### F3-1 업무 상세·등록·수정 화면
- **범위**: C2 패널(`?task=`), C3 모달(`?new=1`) / 버튼은 `can.*`로 표시(Q5 방식) / 확인 창 영향 미리 보기(삭제, 빼기) / E2·E6 처리
- **참고**: ui-spec C2, C3, 1-3, api E-1~E-8, F-1, F-2, F-6
- **코드 영역**: `frontend/components/task/`
- **먼저**: B3-2~B3-4, F2-1
- **완료 확인**: 화면에서 등록(여러 명 제안 포함) → 상세 → 수정 → 삭제 / 다른 계정으로 같은 업무를 먼저 고친 뒤 저장하면 E6 다시 불러오기

#### F3-2 요청함 화면(담당 요청)
- **범위**: C4(팀장만, 남은 시간 순, 승인·거절 사유 창), 팀원이 주소로 접근하면 E2
- **참고**: ui-spec C4, api F-3~F-5, 프로토타입 `#inbox`(정유나 행 상태는 R5)
- **코드 영역**: `frontend/app/teams/[teamId]/inbox`
- **먼저**: B3-3, F3-1
- **완료 확인**: **M3** — 팀원 계정 요청 → 팀장 계정 C4 승인 → 팀원 C2에서 담당자로 보임 / 거절 사유가 요청자 화면에 보이고 다시 요청하면 사라짐

---

### W4. F8·F12 담당자별 상태와 활동 기록

#### B4-1 담당자별 상태 변경과 활동 기록 조회
- **범위**: F-7(같은 값이면 변경·기록 없음, 팀장 대신 변경은 `actor`=팀장·`onBehalfOf`=담당자, STATUS_CHANGED `detail.from/to`) / D-5(커서 50개, `category`, 삭제된 업무는 `deleted=true`)
- **참고**: features F8, F12, 0-3, api F-7, D-5, erd E1
- **코드 영역**: `task/`, `activity/`
- **먼저**: B3-1, B2-1
- **완료 확인**: 통합 테스트 — 남의 담당 건 변경 403, 완료 되돌리기 시 기여도에서 빠지고 기록은 둘 다 남음, 커서로 끝까지 읽으면 `nextCursor=null`

#### F4-1 활동 기록 화면과 상태 선택
- **범위**: C7(날짜 그룹, 50줄 + 더 보기, "(탈퇴한 팀원)", "팀장 OOO가 대신 변경") / C2의 상태 선택·대신 변경
- **참고**: ui-spec C7, C2, 1-2, api D-5, F-7
- **코드 영역**: `frontend/app/teams/[teamId]/log`, `components/task/`
- **먼저**: B4-1, F3-1
- **완료 확인**: **M4** — 상태를 바꾸면 C2의 업무 전체 상태와 C7 기록이 바로 바뀜 / 삭제된 업무 기록은 링크 없음

---

### W5. F9·F10 홈, 필터, 배너·배지

#### B5-1 홈 조회
- **범위**: D-2(영역 4개, 정렬: 마감일 가까운 순 → 마감일 없음 뒤 → 등록 순, `others` 필터 여러 명, 공동 담당 포함 규칙, `can.*`)
- **참고**: features F9, F10, api D-2, architecture 3-4, 6-2
- **코드 영역**: `view/`(HomeViewService)
- **먼저**: B3-4, B4-1
- **완료 확인**: 통합 테스트 — 프로토타입 가상 데이터(erd 4장)를 넣으면 api D-2 예시와 같은 분류·정렬, 필터가 '내 업무'에 영향 없음, 팀원이 아닌 ID는 400

#### B5-2 배너·배지·응답 필요 수
- **범위**: D-1(배지, 배너 급한 순서: 제안 → 요청 → 투표 → 교체·공백. 투표·교체 항목은 W7·W9에서 채움), B-1의 `pendingCount`·`hasOffer` / 색 기준은 상수 한 곳(Q12)
- **참고**: ui-spec C0, 1-3, api D-1, B-1, architecture 6-5
- **코드 영역**: `view/`(SummaryService, MyTeamsSummaryService)
- **먼저**: B5-1, G3
- **완료 확인**: 통합 테스트 — 팀장/팀원별 배지 값, 남은 시간 3·6시간 경계의 `*Level`

#### F5-1 홈 화면과 배너·배지 폴링
- **범위**: C1(그룹 4개 같은 열, 접힘, 다른 사람 업무 10줄 + 더 보기, 빈 상태, 화면 이동 없는 처리) / 필터·접힘을 sessionStorage에 / C0 배너(최대 2줄 + 외 N건)·탭 배지, 30초 폴링(탭이 보일 때만) + 동작 직후 다시 불러오기 / B2·팀 전환의 응답 필요 N건
- **참고**: ui-spec C1, C0, 1-1~1-3, architecture 6-5, 7장, T6, T10, design-guide 화면별 적용, 프로토타입 `#home`
- **코드 영역**: `frontend/app/teams/[teamId]/home`, `layout.tsx`
- **먼저**: B5-1, B5-2, F4-1
- **완료 확인**: **M5** — 홈에서 상태 변경·담당 요청·요청 취소·제안 수락이 화면 이동 없이 됨 / 다른 계정의 요청이 30초 안에 팀장 배지에 반영 / 탭을 닫았다 열면 필터 초기화 / 스크린샷이 프로토타입 `#home`과 같은 배치

---

### W6. F11 대시보드

#### B6-1 대시보드 조회
- **범위**: D-3(진행률 소수점 버림·0건이면 null, 팀원별 현황, 마감 임박 D-3 이내 미완료, 지연, 한 명 필터는 R3 기준)
- **참고**: features F11, F10, 0-2, api D-3, erd C1·C2(R1)
- **코드 영역**: `view/`(DashboardViewService)
- **먼저**: B5-1, G4
- **완료 확인**: 통합 테스트 — `KstClock`을 마감일 전날·당일·다음 날로 바꿔 임박·지연 판정, 임시 목록과 마감일 없는 업무 제외

#### F6-1 대시보드 화면
- **범위**: C5(요약 칸, 두 칸 표, 지연은 흐리게, 팀원 이름 클릭 → 필터)
- **참고**: ui-spec C5, 1-2, design-guide, 프로토타입 `#dashboard`
- **코드 영역**: `frontend/app/teams/[teamId]/dashboard`
- **먼저**: B6-1, F5-1
- **완료 확인**: **M6** — 3~5명 계정으로 실제 팀 흐름(팀 생성 → 초대 → 업무 등록 → 요청·승인 → 상태 변경 → 대시보드)을 처음부터 끝까지 수행 / 이 시점부터 실제 사용 가능

---

### W7. F13 투표 엔진과 예약 작업 기반 — 관문 G5

#### B7-1 예약 작업 기반
- **범위**: `@Scheduled` 실행기(1분 주기), 작업마다 "기한이 지났고 아직 처리 안 된 것"을 찾아 Service 호출, 처리할 때 상태 재확인 + `@Version` / 테스트에서 시계를 당겨 작업을 직접 호출하는 방법
- **참고**: architecture 1장, 3-5, 6-4, features 0-2, F13 완료 기준
- **코드 영역**: `scheduler/`, `common/time`
- **먼저**: B0-2
- **완료 확인**: 테스트 — 같은 작업을 두 번 연달아 실행해도 한 번만 처리, 서버를 다시 시작한 뒤에도 기한이 지난 항목이 처리됨

#### B7-2 투표 엔진
- **범위**: `vote`, `vote_voter`, `ballot` Entity(대상 FK 3개 중 하나 CHECK, 복합 FK) / `VoteEngine`: 열기(명단 고정), 투표, 전원 투표 시 즉시 마감, 기한 마감, 집계(무응답·무효 제외, 응답 0명 부결), 동률 → 재확인 6시간 → 재투표 12시간(새 행) → 최종 결정(D1·D3 결정대로), 결과를 대상 기능에 넘기는 인터페이스, VOTE_RESULT 기록 / 투표 중 탈퇴 처리 함수 / H-1~H-4 / 마감 예약 작업
- **참고**: features F13, 0-2, api H-1~H-4, erd D3~D5, architecture 3-3
- **코드 영역**: `vote/`, `scheduler/`
- **먼저**: B7-1, B4-1, G5
- **완료 확인**: 단위 테스트(가짜 대상) — 찬반·후보 선택 각각 가결/부결/응답 0명/동률 → 재확인에서 바꿈 → 결과, 재투표까지 동률 → 최종 결정 / 통합 테스트 — 투표권자 아님 403, 마감 뒤 투표 409, 진행 중에는 찬반 수가 응답에 없음, 개인별 표는 어떤 응답에도 없음

#### F7-1 투표 화면 골격
- **범위**: C6(내가 할 투표 / 다른 진행 중 / 끝난 투표 7일 접힘), VoteCard 공통(남은 시간, 투표 인원/투표권자, 결과 설명 한 줄, 재확인·최종 결정 카드), 탭 배지·배너의 투표 항목
- **참고**: ui-spec C6, 1-2, 1-3, api H-1~H-4, D-1, 프로토타입 `#votes`(R4·R5는 api 기준)
- **코드 영역**: `frontend/app/teams/[teamId]/votes`, `components/vote/`
- **먼저**: B7-2, F5-1
- **완료 확인**: **M7** — 개발용 데이터로 만든 투표에 여러 계정이 투표, 시계를 당겨 마감·동률 단계 전환이 화면에 반영(실제 대상 투표는 W8에서 확인)

---

### W8. 팀 삭제·팀원 내보내기, 탈퇴·자동 배정, 배정 제안 만료

#### B8-1 나간 사람 처리와 자동 배정
- **범위**: `AutoAssignService`(공동 담당자 제외 → 업무량 → 기여도 → 먼저 참여, 후보 없으면 임시 목록, R1 반영) / `MemberExitService`(완료하지 않은 배정 MEMBER_LEFT, 받은 사람 `source='AUTO'`, 대기 중 요청·제안 취소, 진행 중 투표 명단에서 빼고 표 무효(B7-2 함수), 활동 기록) / F-8 자동 배정 거부(AUTO_ASSIGN_REFUSED) / G-6, G-7 탈퇴(팀장은 409)
- **참고**: features F15-1~F15-3, F15 완료 기준, api F-8, G-6, G-7, erd C2, B3, 3장, architecture 3-3
- **코드 영역**: `task/`, `team/`
- **먼저**: B7-2, B3-4
- **완료 확인**: 단위 테스트 — 받을 사람 고르기의 동률 단계별 사례, 빠지는 건이 0건(F15 완료 기준) / 통합 테스트 — 탈퇴 뒤 다시 참여 가능, 거부 뒤 0명이면 임시 목록

#### B8-2 팀 삭제·팀원 내보내기 요청과 투표
- **범위**: `team_request`(생성 열 UNIQUE) / G-1(팀장이 요청하면 바로 투표, 혼자 남은 팀장은 바로 삭제), G-2, G-3 접수 / F-3 요청함에 팀 요청 합치기 / 12시간 자동 접수 예약 작업 / 투표 결과 실행: 삭제 가결 → `team.deleted_at`, 내보내기 가결 → KICKED·`rejoin_blocked` + MemberExitService / D-6 팀 화면 조회 / 30일 정리 예약 작업(`users.last_team_id` 먼저 NULL)
- **참고**: features F14-1, F14-2, 0-3, api G-1~G-3, F-3, D-6, erd D1, B1, 3장
- **코드 영역**: `teamrequest/`, `team/`, `view/`, `scheduler/`
- **먼저**: B8-1
- **완료 확인**: 통합 테스트 — 같은 대상 요청 중복 409 `VOTE_IN_PROGRESS`, 대상 본인은 투표권 없음, 가결 뒤 대상은 410·다시 참여 409 `REJOIN_BLOCKED`, 삭제 가결 뒤 모든 팀원 410, 시계를 12시간 당기면 자동 접수(`accepted_by` NULL), 30일 뒤 정리

#### B8-3 배정 제안 24시간 미응답 퇴출
- **범위**: 제안 만료 예약 작업 → EXPIRED → EXPELLED(다시 참여 가능) → MemberExitService → MEMBER_EXPELLED 기록
- **참고**: features F6-5, 0-4, erd C3, architecture 6-4, api 4-3(퇴출 뒤 410)
- **코드 영역**: `task/`, `scheduler/`
- **먼저**: B8-1, B7-1
- **완료 확인**: 통합 테스트 — 시계를 24시간 당기면 퇴출되고 맡던 업무가 자동 배정, 응답한 제안은 퇴출 안 됨, 퇴출된 사람이 다시 초대로 참여 가능

#### F8-1 팀 운영 화면과 운영 투표 카드
- **범위**: C8 ① 팀원 목록(내보내기 요청·취소, 상태 열), ⑤ 팀 삭제·나가기(영향 미리 보기, 혼자 남은 팀장) / C4에 팀 요청 행(접수만) / C6 팀 삭제·내보내기 카드 / C1 '자동 배정됨' + [거부]
- **참고**: ui-spec C8 ①⑤, C4, C6, C1 ②, 1-3, api G-1~G-3, G-6, G-7, D-6, F-8
- **코드 영역**: `frontend/app/teams/[teamId]/team`, `inbox`, `votes`, `home`
- **먼저**: B8-1~B8-3, F7-1
- **완료 확인**: **M8** — 4명 팀에서 팀원 내보내기 요청 → 팀장 접수 → 투표 가결 → 대상 화면 B2·E4 문구, 남은 팀원에게 업무 자동 배정 → 받은 사람이 거부 → 임시 목록 / C7에 기록이 순서대로 남음

---

### W9. 팀장 교체, 팀장 내보내기, 팀장 공백 — 관문 G6

#### B9-1 팀장 교체(지원·지명·선출·확정)
- **범위**: `leader_election`, `election_candidate`, `election_nomination` / I-1~I-5 / 지원 마감 예약 작업(1명 확정, 2명 이상 선출 투표, 0명 + 팀장 있음 → 지명, 0명 + 팀장 없음 → 12시간 연장) / 지명 12시간 만료 예약 작업(R2) / 확정: `leader_user_id` 변경 + LEADER_CHANGED / 선출 투표 결과 연결 / H-1 ElectionCard / 교체가 겹칠 때(D4)
- **참고**: features F16, api I-1~I-5, H-1, erd D6~D8, architecture 3-5(R2)
- **코드 영역**: `leader/`, `vote/`, `scheduler/`
- **먼저**: B8-2, G6
- **완료 확인**: 통합 테스트 — 지원자 수 0/1/2명 각 경로, 지명 거절·만료 → 다시 지명 → 모두 거절 → 교체 취소, 확정 뒤 기존 팀장 탈퇴 가능, 선출 동률 처리

#### B9-2 팀장 내보내기와 팀장 공백 모드
- **범위**: `leader_kick_request` / G-4(과반 = floor(팀장 외 수 ÷ 2) + 1, 도달 즉시 KICKED·`leader_user_id` NULL·자동 배정·LEADER_KICKED·교체 자동 시작·대기 중 요청을 바로 투표로), G-5 / 24시간 소멸 예약 작업 / 팀장 공백 모드: F-1·G-1은 즉시 투표(Q15, 잠수 횟수 제외), C-4 모두 보기·C-5·C-6 불가(Q9), 요청함 없음, D-6 `leaderKick`은 팀장에게 null(Q10)
- **참고**: features F14-3, 0-1 권한표, api G-4, G-5, F-1, G-1, C-4~C-6, D-6, erd D2
- **코드 영역**: `leader/`, `task/`, `teamrequest/`, `team/`
- **먼저**: B9-1
- **완료 확인**: 통합 테스트 — 과반 직전·도달 경계, 같은 사람 중복 요청 409, 24시간 소멸, 팀장 응답에 요청 수가 없음, 공백 중 담당 요청이 바로 `ESCALATED`, 내보내진 팀장이 초대로 다시 참여 가능

#### F9-1 팀장 교체·팀장 내보내기 화면
- **범위**: C8 ③(요청 수·과반·남은 시간, 팀장에게 숨김) ④(교체 시작, 투표 시간) / C6 지원·지명·선출 카드 / C0 '팀장 없음'·'교체 진행 중' 배너 / 역할이 바뀌면 탭(C4)·C8 영역이 바뀜
- **참고**: ui-spec C8 ③④, C6, C0, 8장, api G-4, G-5, I-1~I-5, H-1
- **코드 영역**: `frontend/app/teams/[teamId]/team`, `votes`, `layout.tsx`, `components/vote/ElectionCard`
- **먼저**: B9-1, B9-2, F8-1
- **완료 확인**: **M9** — 5명 팀에서 팀원 3명이 팀장 내보내기 요청 → 즉시 실행 → 모든 팀원에게 '팀장 없음' 배너 → 공백 중 담당 요청이 바로 투표 → 지원 2명 → 선출 투표 → 새 팀장 화면에 요청함 탭이 생김

---

### W10. F17 잠수 처리, F18 기록 점검 — 관문 G7

#### B10-1 잠수 처리
- **범위**: `leader_absence` / 담당 요청 12시간 → ESCALATED + 투표(팀장 제외 전원, 24시간) + 잠수 기록(열린 기록이 있으면 1회 유지) / 팀 요청 12시간 자동 접수(B8-2)에서도 잠수 기록 / 팀장이 다시 활동하면 닫기(승인·거절·접수, 자기 지정은 Q14) / 최근 14일 2회 이상 → ABSENCE 교체 자동 시작 / 잠수로 열린 투표의 동률·투표 뒤 요청 상태(D1, D2)
- **참고**: features F17, 0-2, api F-4·F-5·G-3 "잠수 기록 닫기", erd C4, D9, architecture 3-5
- **코드 영역**: `leader/`(AbsenceService), `scheduler/`
- **먼저**: B9-1, G7
- **완료 확인**: 통합 테스트 — 12시간 안에 처리한 요청은 넘어가지 않음, 같은 잠수 구간의 여러 요청은 1회, 14일 안 2회째에 교체 자동 시작, 팀장 공백 중에는 잠수 기록이 생기지 않음

#### B10-2 활동 기록 전체 점검
- **범위**: erd E1 사건 표 10종이 모두 해당 처리에서 남는지 점검, 기록하지 않는 사건(수정·삭제·요청·승인·거절·취소·자기 지정)이 남지 않는지 점검, "(탈퇴한 팀원)" 표시
- **참고**: features F12, F18, 0-3, erd E1, api D-5
- **코드 영역**: `activity/` 및 각 Service
- **먼저**: B10-1
- **완료 확인**: 사건별 통합 테스트 목록 표(사건 → 테스트 이름)가 빠짐없이 통과

#### F10-1 잠수 관련 화면 점검
- **범위**: C6 '팀장 대신 처리' 카드, C4 남은 시간, C1·C2 `myRequest`의 ESCALATED 표시(D2 결정 반영)
- **참고**: ui-spec C6, C4, 3-2 ⑦, api D-2 MyRequest, H-1
- **코드 영역**: `frontend/app/teams/[teamId]/votes`, `home`, `components/task`
- **먼저**: B10-1, F9-1
- **완료 확인**: **M10** — 팀장이 응답하지 않는 상황을 시계로 만들어, 요청이 투표로 넘어가 가결 → 요청자가 담당자가 되고, 두 번째 잠수에서 교체가 시작됨

---

### W11. 선택 기능과 마무리

#### B11-1 / F11-1 칸반 보드(N1) `[선택]`
- **범위**: D-4(`members` 여러 명), C9 3열, 카드 상태 변경은 F-7
- **참고**: features N1, F10, ui-spec C9, api D-4
- **먼저**: B5-1, F6-1
- **완료 확인**: 임시 목록 업무가 나오지 않음, 필터 공동 담당 규칙, 카드 상태 변경이 다른 화면과 일치

#### F11-2 N3 요청 대기 표시 `[선택]`
- **범위**: `myRequest`를 이용한 요청 상태 표시 보강(새 API 없음)
- **참고**: features N3, ui-spec C1 ③, 4장 N3
- **먼저**: F10-1

#### B11-2 토큰 정리와 운영 점검
- **범위**: 만료 토큰 정리 예약 작업, 처리된 `pending_invite` 삭제 확인, 예약 작업 로그
- **참고**: erd 0-2 "실제로 행을 지우는 경우", architecture 3-5
- **먼저**: B7-1

#### F11-3 예외 화면·접근성 점검
- **범위**: E1~E7 전 화면 점검, 읽는 글자 13px 이상·대비 4.5:1, 상태는 색 + 아이콘 + 글자, 좁은 화면(Q6 결정대로)
- **참고**: ui-spec 6장, 1-2, design-guide, CLAUDE.md 디자인 원칙
- **먼저**: W10까지의 F 카드
- **완료 확인**: **M11** — 화면별 headless Chrome 스크린샷 모음과 프로토타입 비교표, 대비 검사 결과

---

### W12. 통합 시나리오와 배포 준비 — 관문 G8

#### X12-1 통합 시나리오 테스트
- **범위**: 아래 시나리오를 백엔드 통합 테스트(시계 조정)와 브라우저 수동 점검 두 가지로 수행
  1. 가입 → 팀 생성 → 초대 → 업무 → 요청·승인 → 상태 → 대시보드(핵심 흐름)
  2. 배정 제안 미응답 퇴출 → 자동 배정 → 거부
  3. 팀원 내보내기 투표 동률 → 재확인 → 재투표 → 최종 결정
  4. 팀장 내보내기 → 공백 중 요청 처리 → 선출 → 확정
  5. 잠수 2회 → 자동 교체
  6. 팀 삭제 → 30일 정리
- **완료 확인**: 6개 시나리오 통과 기록, features의 각 "완료 기준" 체크리스트 전부 체크

#### X12-2 배포 준비
- **범위**: T11 결정(같은 도메인 여부, 운영 메일, 링크 기준 주소)에 따라 쿠키·CORS·메일 설정, 운영 프로필, DB 백업 절차(T8 주의점)
- **참고**: architecture 9장 T4, T7, T8, T11
- **완료 확인**: **M12** — 운영과 같은 구성에서 시나리오 1 통과

---

## 5. 공통 완료 기준과 확인 방법

### 5-1. 모든 카드에 공통
- 카드의 "완료 확인"이 모두 통과합니다.
- 권한은 서버에서 검사합니다. 권한표(features 0-1)의 해당 행마다 "권한 없는 사용자 → 403" 테스트가 있습니다(F5 완료 기준).
- 응답 필드 이름·NULL 규칙·오류 코드가 api-spec과 같습니다. 다르게 만들어야 하면 먼저 api-spec을 고치고 사용자에게 알립니다.
- 테이블·열·제약이 erd와 같습니다.
- 화면 색·글자·간격은 design-guide에 있는 값과 CSS 변수만 씁니다.
- 문서에 없는 정책이 필요해지면 구현을 멈추고 질문합니다(`[확인 필요]`로 표시).

### 5-2. 확인 수단 (제안)

| 수단 | 쓰는 곳 | 방법 |
|---|---|---|
| 백엔드 단위 테스트 | 계산 규칙(업무 상태, 자동 배정, 투표 집계, D-n) | JUnit. DB 없이 |
| 백엔드 통합 테스트 | API 응답, 권한, 제약, 트랜잭션 | Spring Boot Test + **MySQL 테스트 DB**(`teamplan_test`). 생성 열·CHECK가 MySQL 전용이라 H2는 쓰지 않음 |
| 시계 조정 | 12·24시간 규칙, 예약 작업 | `KstClock`에 고정 `Clock` 주입 → 예약 작업 메서드를 직접 호출 |
| 수동 API 확인 | 단계 확인 지점 | `backend/http/*.http` 요청 모음(api-spec 예시 그대로) |
| 화면 확인 | F 카드 | 여러 브라우저 프로필로 계정 여러 개 동시 사용 / headless Chrome 스크린샷(`chrome --headless=new --screenshot=... "http://localhost:3000/..."`)을 프로토타입 같은 화면과 비교 |
| 개발용 데이터 | 화면 확인 | erd 4장의 프로토타입 가상 데이터(팀 "캡스톤 디자인 3조", 5명)를 넣는 local 전용 초기 데이터 |

---

## 6. AI에게 맡길 때

### 6-1. 규칙
- 한 번에 **카드 하나**만 맡깁니다. 결과는 카드 하나 = 커밋(또는 PR) 하나로 받습니다.
- 카드의 "참고" 문서를 먼저 읽게 합니다. 기준 순서는 features.md > ui-spec > api-spec·erd > architecture > 프로토타입입니다.
- 정책을 새로 정하거나, api-spec·erd와 다른 필드·열을 만들지 않게 합니다. 막히면 `[확인 필요]`로 남기고 멈추게 합니다.
- 범위 밖 기능(댓글, 첨부, 이메일·푸시 알림, 소셜 로그인)과 policies.md의 규칙은 넣지 않게 합니다.
- 끝나면 "완료 확인" 항목별 결과(테스트 이름, 실행 결과, 스크린샷)를 보고하게 합니다.

### 6-2. 요청 템플릿

```
[작업 카드] B3-3 담당 요청·취소·요청함·승인·거절
[범위] (카드의 범위를 그대로 붙여 넣기)
[먼저 읽을 문서] CLAUDE.md, (카드의 참고 문서)
[코드 영역] backend/src/main/java/com/teamplan/task/, view/
[이미 끝난 카드] B0-1 … B3-2
[하지 말 것] 범위 밖 카드의 기능, 문서에 없는 정책, api-spec과 다른 필드 이름
[완료 확인] (카드의 완료 확인을 그대로 붙여 넣기) → 항목별 결과를 보고
```

---

## 7. 진행 현황 표

| 단계 | 카드 | 관문 | 상태 |
|---|---|---|---|
| W0 | B0-1, B0-2, F0-1 | G0, G1(F0-1) | 대기 |
| W1 | B1-1, B1-2, B1-3, F1-1 | G1(F1-1) | 대기 |
| W2 | B2-1, B2-2, B2-3, F2-1 | — | 대기 |
| W3 | B3-1, B3-2, B3-3, B3-4, F3-1, F3-2 | G2(B3-4 일부) | 대기 |
| W4 | B4-1, F4-1 | — | 대기 |
| W5 | B5-1, B5-2, F5-1 | G3(B5-2) | 대기 |
| W6 | B6-1, F6-1 | G4 | 대기 |
| W7 | B7-1, B7-2, F7-1 | G5(B7-2) | 대기 |
| W8 | B8-1, B8-2, B8-3, F8-1 | — | 대기 |
| W9 | B9-1, B9-2, F9-1 | G6 | 대기 |
| W10 | B10-1, B10-2, F10-1 | G7 | 대기 |
| W11 | B11-1/F11-1, F11-2, B11-2, F11-3 | — | 대기 |
| W12 | X12-1, X12-2 | G8 | 대기 |
