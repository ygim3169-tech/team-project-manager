# 팀플랜 v1 시스템 설계 (아키텍처)

> 기술 스택: **Next.js(프론트엔드) + Spring Boot · Spring Data JPA(백엔드) + MySQL(DB)** (사용자 결정 2026-12-23)
> 세부 기술과 코드 작성 규칙: Java 21, Spring Boot 4.1.x 안정 버전, Gradle Groovy, Lombok / Next.js App Router, React, JavaScript, CSS, npm / DB 연동 단계에 MySQL 8 + Spring Data JPA. 클래스 구조·문법·Lombok 사용법은 `CLAUDE.md` "개발 업무"를 따릅니다 (사용자 결정 2026-12-24)
> 이 문서는 **구조만** 다룹니다. 범위는 `docs/prd.md`, 기능 규칙과 정책은 `docs/features.md`, 화면은 `docs/ui-spec.md`, 모양은 `docs/design-guide.md`를 따릅니다. 이 문서는 새 정책을 만들지 않습니다.
> 개발 기술 결정(T1~T11)은 9장에 모았습니다. T1~T10은 사용자가 정했고(2026-12-23), 남은 것은 `[확인 필요 T11]`뿐입니다. 기획 쪽 미결 질문(`[확인 필요 Qn]`, ui-spec 9-1)과 번호를 따로 씁니다.
> 테이블 설계의 기준 문서는 `docs/erd.md`입니다. 4장은 요약입니다.
> 아직 실제 프로젝트(`frontend/`, `backend/`)는 만들지 않았습니다.

---

## 1. 전체 구조

```
 브라우저
   │  화면(HTML·JS)
   ▼
 Next.js  ── /api/* 요청(JSON, Access 토큰 헤더) ──▶  Spring Boot  ── JPA ──▶  MySQL
 (화면, 화면 상태)                              (API, 권한, 규칙,          (원본 데이터)
                                                 계산, 예약 작업)
                                                    │
                                                    └──▶ SMTP 메일 (인증 메일·비밀번호 재설정 메일만, 개발 중에는 Gmail SMTP)
```

| 기술 | 맡는 일 | 맡지 않는 일 |
|---|---|---|
| **Next.js** | ui-spec A~E 화면 그리기, 화면 상태(필터, 접힘, 열린 패널, 작성 중 입력), 입력 1차 검사, 남은 시간 카운트다운 표시, 주기적 새로 고침 | 권한 판정, 시간 판정(12시간·24시간·마감 임박), 집계. 화면 검사는 편의일 뿐이고 서버가 다시 검사합니다(F5) |
| **Spring Boot** | REST API, 로그인·JWT 발급과 검증, 권한 검사(features 0-1), 업무 규칙(F1~F18), 서버 계산값, 트랜잭션, 예약 작업, 메일 발송 | 화면 배치와 색 |
| **Spring Data JPA** | Entity와 테이블 연결, 조회·저장 | 업무 규칙 |
| **MySQL** | 원본 데이터 저장(4장, `docs/erd.md`). 활동 기록은 추가만 합니다(0-3) | 계산값 저장(예외: 업무 전체 상태, erd.md 0-1) |

- **예약 작업**은 Spring의 `@Scheduled`로 처리하고, 별도 서버를 두지 않습니다(features 0-2의 모든 시간 규칙).
  - 기한 시각(`expires_at`, `deadline`)을 DB에 저장해 두고, 짧은 주기(예: 1분)로 "기한이 지났는데 아직 처리되지 않은 것"을 찾아 처리합니다.
  - 기한이 DB에 있으므로 서버가 다시 시작돼도 처리가 이어집니다(F13 완료 기준).
- **화면 갱신**은 WebSocket 없이 **주기적으로 다시 불러오기(폴링)**로 합니다. 요청함 배지가 바로 바뀌어야 하는 조건(F7-2)은 30초 폴링과 동작 직후 다시 불러오기로 맞춥니다(T6).

---

## 2. 코드 나누기: 프론트엔드 화면 코드 / 백엔드 API 코드

### 2-1. 저장소 구조 (계획)

```
team-project-manager/
├─ frontend/     Next.js (App Router, JavaScript, npm)                       ← 화면 코드
├─ backend/      Spring Boot 4.1.x (Java 21, Gradle Groovy, Lombok)          ← API 코드
├─ docs/         기획·디자인·설계 문서 (기존)
└─ prototype/    HTML 프로토타입 (기존, 화면 참고용으로 유지)
```

두 프로젝트는 **API 약속(5장)**으로만 연결됩니다. 프론트엔드는 DB를 직접 보지 않고, 백엔드는 화면 모양을 모릅니다.

### 2-2. 프론트엔드 (frontend/)

| 폴더 | 내용 | ui-spec |
|---|---|---|
| `app/(auth)/login`, `signup`, `verify`, `password/forgot`, `password/reset` | 계정 화면 | A1~A5 |
| `app/invite/[token]` | 초대 링크 열기 | B1 |
| `app/teams`, `app/teams/new` | 내 팀 목록(초대 코드 입력 포함), 팀 만들기 | B2, B3 |
| `app/teams/[teamId]/layout.js` | 팀 공통 틀: 상단바·탭·배너·도구줄, 배지 폴링 | C0 |
| `app/teams/[teamId]/home`, `dashboard`, `votes`, `log`, `team`, `inbox`, `kanban` | 팀 안 탭 화면 | C1, C5, C6, C7, C8, C4, C9(선택) |
| `components/task/TaskDetailPanel`, `TaskFormModal` | 화면 위에 띄우는 패널과 모달. 주소의 쿼리 문자열(예: `?task=123`, `?new=1`)로 열고 닫습니다 | C2, C3 |
| `components/ui/` | 공통 요소: 버튼, 알약, 배지, 배너, 열 고정 표, 그룹 머리, 확인 창, 빈 상태 | design-guide 5장 |
| `lib/api.js` | `fetch` 묶음: `NEXT_PUBLIC_API_BASE_URL` + `/api` 경로(8-2), Access 토큰을 메모리에 두고 `Authorization` 헤더에 붙이기, 401이면 `/api/auth/refresh`로 한 번 재발급 후 다시 시도, 오류 응답을 E1~E7로 바꾸기. 별도 HTTP 요청 라이브러리는 쓰지 않습니다 | 6장 |
| `lib/time.js` | 서버가 준 `serverTime`과 기한 시각으로 남은 시간 카운트다운 | 1-2 |
| `styles/` | `prototype/styles.css`에서 옮긴 CSS. 변수 이름은 design-guide 10장 그대로 | design-guide |

- 언어는 JavaScript입니다. 응답 모양은 따로 타입 파일을 두지 않고 `docs/api-spec.md`를 기준으로 합니다.
- 화면은 프로토타입의 HTML·CSS 디자인을 유지하면서 React 컴포넌트로 옮깁니다. `useState`, `useEffect`, 이벤트 처리, `fetch`를 우선 쓰고, UI 라이브러리는 쓰지 않습니다.
- 실패한 응답은 성공처럼 보여 주지 않고 E1~E7(ui-spec 6장)로 처리합니다.

- 화면 코드는 **서버가 준 값을 보여 주기만** 합니다. 예를 들어 행 색 띠, D-n, 버튼을 보일지는 응답의 계산값과 `can*` 플래그(5-3)로 정합니다.
- 프로토타입의 `.wf-note`, `.examples`, `.proto-nav`, `.screen-label`은 옮기지 않습니다(프로토타입 전용).

### 2-3. 백엔드 (backend/) — 기능별 패키지

```
com.teamplan
├─ auth          가입, 로그인, JWT 발급·검증 필터, Refresh 토큰 관리, 이메일 인증, 비밀번호 재설정 (F1)
├─ team          팀, 멤버십, 초대, 팀 선택, 탈퇴 (F2~F4, F15-1)
├─ task          업무, 담당 배정, 배정 제안, 담당 요청, 자기 지정, 자동 배정·거부 (F6~F8, F15-2·3)
├─ teamrequest   팀 삭제·팀원 내보내기 요청과 접수 (F14-1·2)
├─ vote          투표 엔진 (F13)
├─ leader        팀장 내보내기, 팀장 교체, 잠수 처리 (F14-3, F16, F17)
├─ activity      활동 기록 (F12, F18)
├─ view          화면 단위 조회: 홈, 대시보드, 칸반, 요청함, 배너·배지 (F9~F11, F7-2, N1)
└─ common        오류 응답, 권한 검사, 시간(KST) 계산, 메일
```

- 각 기능 패키지 안은 `controller / service / repository / dto / entity`로 나눕니다(3장). 필요 없는 계층 패키지는 만들지 않습니다(예: `view`에는 `entity`가 없습니다).
  - 예: `com.teamplan.task.controller.TaskController`, `com.teamplan.task.service.TaskService`
- `common`도 같은 계층 이름을 씁니다.
  - `common.controller`: `@RestControllerAdvice` 하나(5-3)
  - `common.service`: `KstClock`, `TeamPermission`, 메일 발송
  - `common.dto`: 오류 응답(api-spec 0-4)과 여러 응답이 함께 쓰는 DTO(`UserRef`, `Due`, `TaskRow`, api-spec 0-7), 오류 코드 enum
- **예약 작업**은 따로 `scheduler` 패키지를 두지 않습니다. 해당 기능의 `service` 패키지에 `@Scheduled` 메서드를 가진 클래스를 둡니다(예: `task.service.AssignOfferExpiryScheduler`). 이 클래스는 기한이 지난 항목을 찾아 같은 기능의 Service를 부르기만 합니다(3-5).
- 로그인 검사(JWT)에 필요한 설정 클래스의 위치와 라이브러리는 F1 로그인을 구현할 때 정합니다. 새 라이브러리가 필요하면 그때 승인을 받습니다(CLAUDE.md 개발 업무).

---

## 3. Controller · Service · Repository · DTO · Entity 활용

### 3-1. 계층별 역할

| 계층 | 하는 일 | 하지 않는 일 |
|---|---|---|
| **Controller** | `@RestController`. `@GetMapping`·`@PostMapping`·`@PutMapping`·`@PatchMapping`·`@DeleteMapping`으로 URL 연결, `@PathVariable`·`@RequestParam`·`@RequestBody`로 요청 받기, 요청 DTO 검증(`@Valid`), Service 호출, `ResponseEntity`와 `HttpStatus`로 api-spec의 상태 코드(200·201·204 등) 반환 | 규칙 판단, 데이터 모델을 그대로 반환 |
| **Service** | `@Service`를 붙인 일반 클래스(인터페이스·Impl 없음). 권한 검사(features 0-1), 팀 소속·자료 존재 여부, 업무 규칙, `@Transactional`(`jakarta.transaction.Transactional`)로 한 번에 처리, 활동 기록 남기기, 서버 계산값 만들기, **getter와 `new` 생성자로 데이터 모델 ↔ DTO 직접 변환** | HTTP(요청·응답 객체) 다루기, 검증이 끝나기 전에 저장·수정 |
| **Repository** | DB 연동 전: `@Repository` 일반 클래스에 `ArrayList`를 두고 add와 반복문으로 저장·조회. DB 연동 후: `JpaRepository<Entity, Long>`을 상속한 인터페이스. `save`, `findAll`, `findById`, `deleteById`, `findBy...` 쿼리 메서드를 우선 쓰고, 이것으로 표현할 수 없을 때만 `@Query` | 규칙 |
| **DTO** | 일반 class + private 필드. 요청 DTO: `@Getter`, `@NoArgsConstructor`, 필요한 `@Setter`, 검증 어노테이션(`@NotBlank`, `@NotNull`, `@Size`, `@Min`, `@Max` 중 필요한 것). 응답 DTO: `@Getter`, `@AllArgsConstructor`. 화면에 필요한 모양, 계산값, 버튼 가능 여부를 담음 | record·Builder 사용, Lombok과 같은 코드 중복 작성 |
| **Entity**(데이터 모델) | 테이블과 연결(`@Entity`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`), `@Getter`, `@NoArgsConstructor`, 필요한 매개변수 생성자, 자기 상태를 바꾸는 의미가 분명한 수정 메서드(`approve()`, `cancel()`, `changeStatus()`) | API 응답으로 직접 나가기(지연 로딩 문제, 내부 열 노출 방지), 전체 `@Setter`·`@Data` |

- Controller와 Service는 `@RequiredArgsConstructor`와 `private final` 필드로 생성자 주입을 씁니다.
- 별도 Mapper 클래스나 매핑 프레임워크를 두지 않습니다. 여러 화면이 같은 행 모양(예: `TaskRow`)을 쓰면, 그 변환은 해당 Service의 일반 메서드로 둡니다.
- 정해진 상태값(업무 상태, 요청 상태, 오류 코드 등)은 enum으로 표현합니다.

### 3-2. 예: 담당 요청과 요청 취소 (F7-1)

```
POST   /api/teams/{teamId}/tasks/{taskId}/assign-requests
DELETE /api/teams/{teamId}/assign-requests/{requestId}

AssignRequestController  (@RestController, @RequiredArgsConstructor)
  └ @PostMapping request(@PathVariable teamId, @PathVariable taskId, 로그인 사용자)
        → ResponseEntity<AssignRequestResponse> (HttpStatus.CREATED)
AssignRequestService  (@Service, @Transactional)
  ├ 팀원인지, 팀장이 아닌지 확인                        (0-1)
  ├ 업무가 삭제되지 않았는지, 이미 담당자인지, 이미 요청 중인지 (F7-1 처리할 수 없는 경우)
  ├ 검사를 모두 통과한 뒤에만 AssignRequest 저장 (requested_at 저장 → F17의 12시간 기준)
  ├ 활동 기록은 남기지 않음                            (F7-3)
  └ new AssignRequestResponse(request.getId(), ...) 로 직접 변환
AssignRequestRepository
  └ DB 연동 전: ArrayList를 반복문으로 찾기 / 연동 후: existsByTaskIdAndRequesterIdAndStatus(...)
AssignRequest (데이터 모델)
  └ cancel(): 대기 상태일 때만 취소로 바뀜. 아니면 Service가 409 ALREADY_HANDLED(E6)로 응답
```

### 3-3. 여러 기능이 함께 쓰는 처리

같은 규칙이 여러 화면과 예약 작업에서 쓰이므로, 한 곳에 모아 둡니다.

| 클래스 | 규칙 | 부르는 곳 |
|---|---|---|
| `TaskStatusCalculator` | 업무 전체 상태(F8 완료 기준)와 임시 목록 여부를 계산해 `task.status`·`task.unassigned`에 저장. 이 두 열을 고치는 곳은 여기뿐입니다 | 담당 배정이 바뀌는 모든 처리(배정, 상태 변경, 빼기, 거부, 나간 사람 처리) |
| `MemberExitService` | 탈퇴·내보내기·미응답 퇴출 공통 처리 → 완료하지 않은 담당 건을 F15-2로 자동 배정 → F18 기록 | F6-5 예약 작업, F14 투표 결과, F14-3, F15-1 |
| `AutoAssignService` | F15-2 받을 사람 고르기(공동 담당자 제외 → 업무량 → 기여도 → 먼저 참여한 순서) | `MemberExitService` |
| `VoteEngine` | F13 마감, 집계, 응답자 0명은 부결, 동률이면 재확인(6시간)·재투표(12시간)·최종 결정. 결과는 투표 목적(`vote.purpose`)에 따라 if/else로 해당 Service 메서드를 직접 부릅니다(공통 인터페이스를 두지 않음) | 팀 삭제·내보내기, 잠수 투표, 팀장 선출, 예약 작업 |
| `ActivityLogService` | 기록 추가만(수정·삭제 메서드 없음, 0-3) | 기록 대상 사건이 있는 모든 Service |
| `KstClock` (common) | 지금 시각, KST 날짜, D-n, 마감 임박(D-0~D-3)·지연 판정(마감일 23:59 기준, 0-2) | 모든 시간 판정 |
| `TeamPermission` (common) | 팀원인지, 팀장인지, 등록자·담당자인지 확인 | 모든 팀 Service |

- 위 클래스는 모두 `@Service`를 붙인 일반 클래스입니다. 해당 기능이 처음 필요한 단계에서 만들고, 미리 만들어 두지 않습니다.

### 3-4. 화면 조회용 Service (view 패키지)

화면 하나가 API 하나로 필요한 값을 모두 받도록, 조회 전용 Service가 응답 DTO를 만듭니다.

| Service | 응답 DTO | 담는 계산값 |
|---|---|---|
| `HomeViewService` | `HomeResponse` | 영역 4개(받은 배정 제안 / 내 업무 / 담당자 없는 업무 / 다른 사람 업무), 정렬(F9), 업무 상태, D-n·지연, 응답 남은 시간의 기한, 내 요청 상태·거절 사유, 행마다 `can*` |
| `DashboardViewService` | `DashboardResponse` | 진행률(완료 ÷ 임시 목록이 아닌 업무), 팀원별 현황, 마감 임박, 지연(F11), 한 명 필터 |
| `InboxViewService` | `InboxResponse` | 담당 요청·팀 삭제·팀원 내보내기 요청을 한 목록으로, 12시간 기한, 남은 시간이 적은 순 |
| `SummaryService` | `TeamSummaryResponse` | 배너 항목과 급한 순서(ui-spec 1-3), 탭 배지(요청함·투표), 팀장 공백·교체 진행 여부 |
| `MyTeamsSummaryService` | `MyTeamsResponse` | 팀별 "응답 필요 N건"과 색(배정 제안이 있으면 빨강), 응답 필요가 있는 팀을 앞에 둠 |

- **권한 플래그 `can*`**: 예: `canEdit`, `canDelete`, `canRequest`, `canCancelRequest`, `canSelfAssign`, `canPropose`, `canRemoveAssignee`, `canReject`.
  - 화면은 이 값으로 버튼을 보일지 정합니다. 권한이 없으면 숨기고, 상태 때문에 막혔으면(`blockedReason`) 비활성 + 이유를 보여 줍니다(Q5 AI 판단, 사용자 위임 2026-12-28).
  - 버튼을 누르면 서버가 같은 규칙으로 다시 검사합니다.
- **확인 창 숫자**(ui-spec 1-3 "영향 미리 보기")
  - 예: 나가면 자동 배정될 업무 N건, 삭제하면 함께 취소될 요청·제안 N건.
  - 미리 보기 API(예: `GET .../leave/preview`)나 해당 조회 응답에 담아 서버가 계산합니다.

### 3-5. 예약 작업 (각 기능의 service 패키지)

예약 작업 클래스는 **기한이 지난 항목을 찾아 Service를 부르기만** 합니다. 규칙은 Service에 둡니다. 클래스는 해당 기능의 `service` 패키지에 두고, 그 기능을 구현하는 단계에서 만듭니다(2-3).

| 작업 | 찾는 조건 | 부르는 Service |
|---|---|---|
| 배정 제안 미응답 퇴출 | 대기 중이고 24시간이 지난 제안 | `AssignOfferService.expire()` → `MemberExitService` |
| 담당 요청 투표 전환 | 대기 중이고 12시간이 지난 담당 요청 | `AbsenceService`(F17-1 투표 생성, 잠수 기록) |
| 운영 요청 자동 접수 | 접수 대기이고 12시간이 지난 팀 삭제·내보내기 요청 | `TeamRequestService.autoAccept()` |
| 투표 마감과 동률 단계 | 진행 중이고 기한이 지난 투표 | `VoteEngine.close()` |
| 팀장 내보내기 요청 소멸 | 첫 요청부터 24시간이 지났고 과반에 이르지 못한 요청 | `LeaderKickService.expire()` |
| 팀장 지원 마감 | 지원 기간(12시간)이 끝난 교체 절차 | `LeaderElectionService.closeApplication()` |
| 삭제된 팀 정리 | 삭제한 지 30일이 지난 팀 | `TeamCleanupService` |
| 만료 토큰 정리 | 만료된 Refresh·인증·재설정 토큰 | `TokenCleanupService` |

- 같은 항목을 두 번 처리하지 않도록, 처리할 때 상태를 다시 확인하고 낙관적 잠금(4-3)을 씁니다.

---

## 4. 데이터 모델 (요약)

테이블, 열, 제약, 등록·수정·삭제 규칙은 **`docs/erd.md`가 기준**입니다. 데이터 모델은 테이블마다 하나씩 만들고, 필드와 자료형은 erd.md와 api-spec.md에 맞춥니다(BIGINT 식별자는 `Long`).

**저장 단계** (CLAUDE.md 개발 업무)

| 단계 | 데이터 모델 | Repository | 테스트 데이터 |
|---|---|---|---|
| DB 연동 전 | 일반 class(`@Getter`, `@NoArgsConstructor`, 필요한 생성자·수정 메서드) | `@Repository` 일반 클래스 + `ArrayList`, add와 반복문으로 저장·조회, ID는 저장소가 1부터 차례로 붙임 | 서버 안에만 둠(erd.md 4장의 프로토타입 가상 데이터). 모든 Service가 같은 저장소 객체를 공유 |
| DB 연동 후 | `@Entity` + `@Id` + `@GeneratedValue(strategy = GenerationType.IDENTITY)` | `JpaRepository<Entity, Long>` 인터페이스 | 실제 데이터가 있는 DB의 테이블·데이터는 임의로 지우거나 초기화하지 않음 |

- 관계를 자바에서 어떻게 매핑할지(`@ManyToOne`으로 둘지, ID 값으로 둘지)는 DB 연동 단계에서 erd.md와 정책에 맞춰 정합니다.
- 아래의 생성 열·CHECK·`@Version` 같은 DB 보호 장치는 DB 연동 후에만 동작합니다. 그래서 같은 규칙(중복 요청, 이미 처리됨 등)을 Service에서도 항상 검사합니다(erd.md 0-2).

| 영역 | 테이블 (Entity) | 관련 기능 |
|---|---|---|
| 계정 | `users`, `refresh_token`, `email_verification_token`, `password_reset_token`, `pending_invite` | F1, F2 |
| 팀 | `team`(팀장은 `leader_user_id`), `invite`, `team_member`(팀·사람당 한 행) | F2~F5, F15-1 |
| 업무 | `task`(전체 상태·임시 목록 여부 저장), `task_assignment`(담당자별 상태), `assign_offer`, `assign_request` | F3, F6~F11, F15 |
| 팀 운영 | `team_request`, `leader_kick_request`, `vote`, `vote_voter`, `ballot`, `leader_election`, `election_candidate`, `election_nomination`, `leader_absence` | F13~F17 |
| 기록 | `activity_log`(추가만) | F12, F18 |

- **저장하지 않고 계산하는 값**: D-n·마감 임박·지연, 남은 시간(기한 시각만 저장), 진행률, 팀원별 현황, 업무량, 기여도, 배지 수·배너·응답 필요 N건, 투표권 여부와 집계, 팀장 내보내기 과반 여부, 최근 14일 잠수 횟수, 버튼 가능 여부(`can*`)
- **예외로 저장하는 계산값**: 업무 전체 상태와 임시 목록 여부(`task.status`, `task.unassigned`). `TaskStatusCalculator`만 갱신합니다(사용자 결정 2026-12-23).
- **삭제**: 업무와 팀은 `deleted_at` 소프트 삭제입니다. 팀은 30일 뒤 실제로 지웁니다.
- **활동 기록**: Entity에 `@Immutable`을 붙이고 변경 메서드를 두지 않습니다.
- **동시 요청 보호**(기술 처리이고 정책이 아닙니다)
  - 막을 일: 이중 승인, 이중 투표, 예약 작업과 사용자 동작의 겹침
  - 방법: 조건부 UNIQUE(생성 열, erd.md 0-2)와 `@Version` 낙관적 잠금
  - 충돌하면 409로 응답하고, 화면은 E6를 보여 줍니다.

---

## 5. API 설계

### 5-1. 공통 규칙
- 기본 경로는 `/api`입니다. 팀 안의 자원은 `/api/teams/{teamId}/...` 아래에 둡니다.
  - 모든 요청에서 로그인, 이메일 인증, 팀원인지를 먼저 확인합니다(F1-3, F5).
- 요청과 응답은 JSON입니다. 시각은 KST 오프셋을 붙인 ISO-8601(예: `2026-12-22T18:00:00+09:00`)로, 마감일은 `YYYY-MM-DD`로 주고받습니다.
- 로그인이 필요한 요청은 `Authorization: Bearer <Access 토큰>` 헤더를 붙입니다.
- 조회 응답에는 `serverTime`을 담습니다. 프론트엔드는 이 값을 기준으로 카운트다운합니다.

### 5-2. 기능별 엔드포인트

요청·응답 필드, 오류, 권한, 입력 검증 등 API의 자세한 내용은 **`docs/api-spec.md`가 기준**입니다. 아래 표는 요약입니다.

| 기능 | 메서드 · 경로 | 화면 |
|---|---|---|
| F1-1 가입 | `POST /api/auth/signup` | A2 |
| F1-2 로그인·로그아웃·내 정보 | `POST /api/auth/login`, `POST /api/auth/refresh`(Refresh 쿠키로 Access 재발급), `POST /api/auth/logout`, `GET /api/auth/me` | A1, C0 |
| F1-3 이메일 인증 | `POST /api/auth/verify-email`, `POST /api/auth/verify-email/resend` | A3 |
| F1-4 비밀번호 재설정 | `POST /api/auth/password-reset/request`, `POST /api/auth/password-reset/confirm` | A4, A5 |
| F2 팀 목록·선택 | `GET /api/me/teams`(팀별 응답 필요 N건 포함), `PUT /api/me/last-team` | B2, C0 |
| F3 팀 생성 | `POST /api/teams` (과제 목록 포함) | B3 |
| F4-1, F4-3 초대 | `GET /api/teams/{id}/invite`, `PATCH /api/teams/{id}/invite`(유효기간), `POST /api/teams/{id}/invite/reissue` | C8 |
| F4-2 참여 | `GET /api/invites/{token}`(팀 이름·인원), `POST /api/invites/{token}/join`, `POST /api/invites/join-by-code` | B1, B2 |
| F6-1~3 업무 | `POST /api/teams/{id}/tasks`, `GET·PATCH·DELETE /api/teams/{id}/tasks/{taskId}` | C2, C3 |
| F6-4 담당자 빼기 | `DELETE /api/teams/{id}/tasks/{taskId}/assignees/{userId}` | C2 |
| F6-5 배정 제안 (여러 명 가능) | `POST /api/teams/{id}/tasks/{taskId}/offers`, `POST /api/teams/{id}/offers/{offerId}/accept`, `.../reject` | C1, C2, C3 |
| F7-1 담당 요청·취소 | `POST /api/teams/{id}/tasks/{taskId}/assign-requests`, `DELETE /api/teams/{id}/assign-requests/{reqId}` | C1, C2 |
| F7-2, F7-3 요청함·승인·거절 | `GET /api/teams/{id}/inbox`, `POST /api/teams/{id}/assign-requests/{reqId}/approve`, `.../reject`(사유) | C4 |
| F7-4 자기 지정 | `POST /api/teams/{id}/tasks/{taskId}/self-assign` | C1, C2 |
| F8 상태 변경 | `PATCH /api/teams/{id}/tasks/{taskId}/assignees/{userId}/status` (본인 또는 팀장이 대신) | C1, C2, C9 |
| F9 홈 | `GET /api/teams/{id}/home?others=userId,userId` | C1 |
| F10 필터 | 홈(`others`), 대시보드(`member`), 칸반(`members`) 조회의 매개변수 | C1, C5, C9 |
| F11 대시보드 | `GET /api/teams/{id}/dashboard?member=userId` | C5 |
| F12, F18 활동 기록 | `GET /api/teams/{id}/activity?cursor=&size=50` | C7 |
| 배너·배지 | `GET /api/teams/{id}/summary` (폴링 대상) | C0 |
| F13 투표 | `GET /api/teams/{id}/votes`(진행 중 + 최근 7일 끝난 투표), `POST /api/teams/{id}/votes/{voteId}/ballots`, `PUT .../ballots/me`(재확인 중 표 바꾸기), `POST .../decide`(최종 결정) | C6 |
| F14-1·2 팀 삭제·내보내기 요청 | `POST /api/teams/{id}/team-requests`, `DELETE .../team-requests/{reqId}`(취소), `POST .../team-requests/{reqId}/accept`(접수) | C8, C4 |
| F14-3 팀장 내보내기 | `POST /api/teams/{id}/leader-kick`, `DELETE /api/teams/{id}/leader-kick`(내 요청 취소) | C8 |
| F15-1 탈퇴 | `GET /api/teams/{id}/leave/preview`, `POST /api/teams/{id}/leave` | C8 |
| F15-3 자동 배정 거부 | `POST /api/teams/{id}/tasks/{taskId}/assignees/me/refuse` | C1, C2 |
| F16 팀장 교체 | `POST /api/teams/{id}/leader-election`(시작, 투표 시간), `.../apply`(지원), `.../nominations`(지명), `.../nominations/{nominationId}/accept`·`reject` | C8, C6 |
| C8 팀 화면 | `GET /api/teams/{id}` (팀원, 진행 중인 요청, 팀장 내보내기·교체 상태, 미리 보기 숫자) | C8 |
| N1 칸반 | `GET /api/teams/{id}/kanban?members=` | C9 |

- F17(잠수 처리)은 예약 작업이 처리하므로 사용자 API가 없습니다. 결과는 투표 목록과 배너로 보입니다.

### 5-3. 오류 응답

```json
{ "code": "ALREADY_HANDLED", "message": "이미 처리되었습니다.", "fieldErrors": [] }
```

| HTTP | 경우 | 화면 (ui-spec 6장) |
|---|---|---|
| 400 | 입력 오류(`fieldErrors`에 입력란별 이유) | 해당 입력란 아래, 입력값 유지 |
| 401 | Access 토큰 없음·만료 → 화면이 refresh를 한 번 시도. Refresh 토큰도 없거나 만료 | E3 → A1 |
| 403 | 권한 없음 / 이메일 미인증 | E2 / E5 → A3 |
| 404 | 없는 주소·업무·팀 | E1 |
| 409 | 이미 처리됨·취소됨·마감됨·만료됨, 다른 사람이 먼저 담당자가 됨, 같은 대상 투표 진행 중 | E6 |
| 410 | 팀에 속하지 않게 됨(`NOT_A_MEMBER`). 사유(내보내짐·퇴출·팀 삭제)는 알리지 않음 (사용자 결정 2026-12-23) | E4 → B2 |
| 429 | 로그인 잠금, 인증 메일 재발송 제한(`retryAfter` 포함) | A1, A3 |
| 5xx | 서버 오류 | E7 |

에러 처리 방식
- api-spec 0-4에 공통 오류 JSON 형식이 있으므로, `common.controller`에 `@RestControllerAdvice` **하나**를 두고 필요한 `@ExceptionHandler`만 만듭니다.
- Service는 `org.springframework.web.server.ResponseStatusException`과 `HttpStatus`로 오류를 던집니다. 사유(reason)에는 api-spec 0-5의 오류 코드 이름을 넣습니다.
  - 예: `throw new ResponseStatusException(HttpStatus.CONFLICT, "ALREADY_HANDLED");`
  - 오류 코드와 화면 문구는 `common.dto`의 오류 코드 enum에 모읍니다.
  - 별도 예외 클래스는 만들지 않습니다. 예외는 `common.dto.ValidationFailedException` 하나입니다. `ResponseStatusException`을 상속하고, Service에서 판단하는 입력란 오류(예: 과거 마감일 `PAST_DATE`)를 `fieldErrors`에 담습니다. `ResponseStatusException`은 입력란별 오류를 담을 수 없기 때문입니다.
- `@RestControllerAdvice`의 처리
  - `ValidationFailedException` → 400 `VALIDATION_FAILED` + 담긴 `fieldErrors`
  - `ResponseStatusException` → 상태 코드 그대로, 사유의 코드로 `code`·`message`를 채움
  - `@Valid` 실패(`MethodArgumentNotValidException`) → 400 `VALIDATION_FAILED` + `fieldErrors`
  - 요청 본문 형식 오류(예: 마감일이 날짜가 아님) → 400 `VALIDATION_FAILED` + 해당 입력란의 `INVALID_FORMAT`
  - 그 밖의 예외 → 500 `INTERNAL_ERROR`
- 조회 실패를 200 응답의 `null`로 돌려주지 않습니다. 없는 대상은 404, 상태가 맞지 않으면 409처럼 명세의 코드로 응답합니다.

### 5-4. 시간 처리
- DB와 서버는 KST(Asia/Seoul)로 시각을 저장하고 다룹니다(사용자 결정 2026-12-23, T9).
- KST 날짜 판정(마감 임박 D-0~D-3, 마감일 23:59, 0-2)은 백엔드 `KstClock`에서만 합니다. 프론트엔드는 결과(`dueLabel: "D-2"`, `dueLevel: "warn"`)를 받아 보여 줍니다.
- 남은 시간은 서버가 기한 시각을 주고, 프론트엔드가 `serverTime`과의 차이로 1초마다 줄여 보여 줍니다.
  - 3시간·6시간 색 기준(ui-spec 1-2, Q12)도 프론트엔드 표시 규칙으로 둡니다.
  - 실제 판정(만료·전환)은 서버의 예약 작업이 합니다.

---

## 6. 데이터가 오가는 과정

### 6-1. 로그인과 첫 화면
```
A1 [로그인] ─POST /api/auth/login─▶ AuthService: 이메일·비밀번호 확인, 5번 실패 잠금 검사
                                    └ 성공: Access 토큰(짧게, 응답 본문) + Refresh 토큰(14일, HttpOnly 쿠키)
                                            refresh_token 테이블에 해시 저장
Next.js: Access 토큰을 메모리에 보관 ─GET /api/auth/me─▶ { 인증 여부, 마지막에 본 팀 }
   ├ 미인증 → A3
   ├ 마지막에 본 팀 있음 → /teams/{id}/home
   └ 없음·삭제됨·내보내짐 → /teams (B2)

새로 고침·다시 접속: 메모리의 토큰이 없으므로 POST /api/auth/refresh → 새 Access 토큰 (Refresh 토큰도 새로 교체)
Access 토큰 만료(401): lib/api.js가 refresh를 한 번 시도 → 성공하면 원래 요청 다시 보냄 / 실패하면 E3 → A1
로그아웃: POST /api/auth/logout → 그 기기의 Refresh 토큰 무효화, 화면은 메모리의 Access 토큰 삭제
```

### 6-2. 홈 불러오기 (조회)
```
C1 진입 ─GET /api/teams/{id}/home─▶ HomeController
  → HomeViewService
      ├ TeamPermission: 팀원인지 확인
      ├ Repository: 업무, 담당 배정, 받은 배정 제안, 내 담당 요청 조회
      ├ task.status·unassigned(저장된 값) 사용, KstClock으로 D-n 계산
      ├ 영역 4개로 나누고 정렬, 행마다 can* 계산
  ← HomeResponse(DTO) + serverTime
Next.js: 표 그리기, 필터·접힘 상태는 sessionStorage 값 적용
```

### 6-3. 상태 바꾸기 (변경, F8)
```
C1 '내 업무' 상태 선택 ─PATCH .../assignees/{me}/status { "status": "DONE" }─▶
  TaskAssignmentService (@Transactional)
      ├ 본인 담당인지 또는 팀장인지 확인 (0-1)
      ├ TaskAssignment.changeStatus()
      ├ TaskStatusCalculator로 업무 전체 상태를 다시 계산해 task에 저장
      └ ActivityLogService.record(상태 변경, 대신 변경이면 실제로 바꾼 사람도)
  ← 바뀐 행 DTO
Next.js: 그 행만 바꿔 그림 (화면 이동 없음, F9 완료 기준)
```

### 6-4. 예약 작업 (F6-5 미응답 퇴출)
```
@Scheduled (1분마다) task.service.AssignOfferExpiryScheduler
  → AssignOfferRepository: 대기 중이고 expires_at이 지난 제안 조회
  → AssignOfferService.expire(offer)  (@Transactional)
      ├ 제안 상태를 만료로, 업무는 임시 목록에 그대로
      └ MemberExitService.expel(member, 사유=미응답 퇴출)
            ├ TeamMember 종료(다시 참여 가능)
            ├ AutoAssignService: 완료하지 않은 담당 건 자동 배정(F15-2)
            └ ActivityLogService: 퇴출 기록(F18)
다음 폴링: 당사자 → 410(E4) → B2 / 다른 팀원 → 바뀐 목록·기록
```

### 6-5. 배너·배지 폴링
```
팀 화면이 열려 있고 브라우저 탭이 보이는 동안 ─GET /api/teams/{id}/summary (주기 T6)─▶
  SummaryService: 받은 배정 제안, (팀장) 처리할 요청, 하지 않은 투표, 팀장 교체·공백
  ← 배너 항목(급한 순서), 탭 배지 수, 가장 급한 기한
Next.js: C0 배너·배지 갱신. 숫자가 바뀌면 보고 있는 목록도 다시 불러옴
```

---

## 7. 프론트엔드 상태 관리

| 상태 | 둘 곳 | 이유 |
|---|---|---|
| 서버 데이터(업무, 투표, 기록) | 화면 컴포넌트의 React state. 화면에 들어올 때와 동작 뒤에 다시 불러옴 | 원본은 서버. 별도 상태 관리 라이브러리는 쓰지 않음 |
| Access 토큰 | 메모리(`lib/api.js` 안의 변수). localStorage에 두지 않음 | 토큰 탈취(XSS) 피해를 줄임. 새로 고침하면 refresh로 다시 받음 |
| 지금 보는 팀 | 주소(`/teams/{teamId}`) + 서버의 '마지막에 본 팀' | F2 |
| 열린 패널·모달 | 주소의 쿼리 문자열 | 뒤로 가기로 닫히고, 주소를 공유할 수 있음 |
| 담당자 필터, 그룹 접힘, [더 보기] 펼친 개수 | 팀·화면별로 `sessionStorage` (T10) | "접속한 동안 유지, 다시 접속하면 초기화"(F10, ui-spec 1-1) |
| 작성 중 입력과 '바뀐 내용 있음' 표시 | 폼 컴포넌트 state | 닫기 확인(ui-spec 1-3) |
| 입력란 오류, 불러오는 중, 오류(E7 다시 시도) | 컴포넌트 state | — |
| 남은 시간 카운트다운 | `serverTime`과의 차이 + 1초 타이머 | 표시만 하고 판정은 서버 |

---

## 8. 로컬 개발 연결

### 8-1. 실행 구성

| 구성 | 주소 | 실행 |
|---|---|---|
| MySQL 8 | `localhost:3306`, DB `teamplan` | 로컬에 설치한 MySQL. **DB 연동 단계부터** 사용 |
| Spring Boot 4.1.x (Java 21) | `http://localhost:8080` | IntelliJ에서 `TeamplanApplication` 실행(▶) (Gradle Groovy `build.gradle`, 프로필 `local`) |
| Next.js | `http://localhost:3000` | `npm run dev` |

- 의존성은 그 단계에 필요한 것만 추가합니다. 예: DB 연동 전에는 Web·Validation·Lombok·테스트, DB 연동 단계에 Data JPA·MySQL 드라이버, 메일 기능 단계에 Mail.

### 8-2. 연결 방식 (환경 변수 + CORS, 사용자 결정 2026-12-28)

```
브라우저(http://localhost:3000) → NEXT_PUBLIC_API_BASE_URL(http://localhost:8080)/api/...
```

- 화면 코드(`lib/api.js`)가 `NEXT_PUBLIC_API_BASE_URL` 주소로 백엔드를 직접 부릅니다. 이 값은 `next build`·`npm run dev`를 시작할 때 코드에 들어가므로, 바꾸면 다시 시작합니다.
- 화면(3000)과 API(8080)의 출처가 달라서 백엔드에 CORS를 켭니다(`common/controller/CorsConfig`).
  - 허용 출처는 `application.yaml`의 `teamplan.cors.allowed-origin` 하나입니다. 지금은 로컬 프론트엔드 주소 `http://localhost:3000`만 허용합니다(사용자 결정 2026-12-28).
  - 허용 메서드는 `GET`, `POST`, `PATCH`, `DELETE`이고(사용자 결정 2026-12-28), 허용 헤더는 `Content-Type`, `Authorization`입니다(2026-12-29).
  - 브라우저는 `localhost`와 `127.0.0.1`을 다른 출처로 봅니다. 화면은 `http://localhost:3000`으로 엽니다. `http://127.0.0.1:3000`으로 열면 API 요청이 CORS로 막히고 화면에 "잠시 후 다시 시도해 주세요."가 나옵니다.
  - 허용 메서드·헤더는 지금 쓰는 API에 필요한 것만 둡니다(GET·POST, `Content-Type`). 새 API를 붙일 때 함께 늘립니다.
- Refresh 토큰 쿠키 (T1, T4 결정 사용자 결정 2026-12-29)
  - CORS credentials를 허용하고, 화면은 로그인·재발급·로그아웃 요청에만 `credentials: "include"`를 붙입니다. 다른 API는 Bearer 헤더로만 인증합니다.
  - API 주소는 `http://localhost:8080`으로 씁니다. 화면(`localhost:3000`)과 사이트 이름이 같아야 SameSite=Strict 쿠키가 전송됩니다. `127.0.0.1`로 적으면 다른 사이트가 되어 로그인이 유지되지 않습니다.
  - Secure 쿠키는 Chrome이 `http://localhost`에서도 받습니다. 배포 주소(T11)는 HTTPS와 같은 사이트 구성을 전제로 합니다.

### 8-3. 설정 파일
- 백엔드 `application-local.yml` (DB·메일 항목은 해당 단계에서 추가)
  - DB 접속 정보(`teamplan_dev`), `spring.jpa.hibernate.ddl-auto=validate`, `spring.sql.init.mode=never` (사용자 결정 2026-12-28). 비밀번호는 커밋하지 않는 `application-local.yaml`에 두고 `spring.config.import`로 읽습니다
  - 시간대: JDBC URL에 `connectionTimeZone=Asia/Seoul`, Hibernate `jdbc.time_zone=Asia/Seoul`. JVM은 `-Duser.timezone=Asia/Seoul`로 실행합니다.
  - JWT 서명 키, Access 토큰 유효시간(예: 30분), Refresh 토큰 유효시간(14일)
  - Gmail SMTP: `smtp.gmail.com:587`, 계정, **앱 비밀번호**(Google 계정에 2단계 인증이 켜져 있어야 발급됨)
  - 메일에 넣을 링크 기준 주소 `http://localhost:3000`
- 프론트엔드 `.env.local`: `NEXT_PUBLIC_API_BASE_URL=http://127.0.0.1:8080`
- 백엔드 `application.yaml`: `teamplan.cors.allowed-origin=http://localhost:3000`
- JWT 서명 키, DB 비밀번호, Gmail 앱 비밀번호 같은 비밀값은 저장소에 올리지 않습니다. 예시 파일(`application-local.example.yml`, `.env.example`)만 올립니다.

---

## 9. 기술 결정 (T1~T11)

T1~T10은 사용자가 정했습니다(사용자 결정 2026-12-23).

| # | 항목 | 결정 | 이유·주의점 |
|---|---|---|---|
| T1 | 인증 방식 | **JWT**. Access 토큰은 짧게(예: 30분) 화면 메모리에 두고 `Authorization` 헤더로 보냄. Refresh 토큰은 14일, HttpOnly·Secure·SameSite=Strict 쿠키(Path=`/api/auth`) | "14일 로그인 유지"(F1-2)는 Refresh 토큰으로 지킵니다. 로그아웃하면 Refresh 토큰을 무효로 하고, 화면은 Access 토큰을 버립니다. 처음 추천은 세션이었으나 CSRF 논의 뒤 JWT로 정했습니다 |
| T2 | 로그인 상태 저장 | 세션 저장소는 없음. **Refresh 토큰 해시를 MySQL `refresh_token`에 저장**하고, 재발급할 때마다 새 토큰으로 교체 | 서버를 다시 시작해도 로그인이 유지되고 새 서버가 필요 없습니다. 비밀번호를 재설정하면 모든 Refresh 토큰을 무효로 합니다 |
| T3 | CSRF | **사용하지 않음(disable)** | 인증을 헤더로 보내므로 다른 사이트가 요청을 흉내 낼 수 없습니다. 쿠키를 쓰는 refresh는 SameSite=Strict로 보호합니다 |
| T4 | CORS | **허용 출처 하나만 켬** (사용자 결정 2026-12-28). 로컬은 `http://localhost:3000`. 화면은 `NEXT_PUBLIC_API_BASE_URL`로 백엔드를 직접 부름 | 처음 결정은 Next.js 프록시(CORS 없음)였습니다. Refresh 토큰 쿠키를 위해 credentials 허용, API 주소는 화면과 같은 사이트(`localhost`) (사용자 결정 2026-12-29, 8-2). 배포 주소는 T11에서 정합니다 |
| T5 | Next.js 렌더링 | **로그인 뒤 화면은 클라이언트 컴포넌트**에서 API 호출 | Access 토큰이 브라우저 메모리에만 있어서 서버 컴포넌트는 토큰을 모릅니다. 검색 노출이 필요 없는 서비스입니다 |
| T6 | 폴링 주기 | 팀 화면 `summary` **30초**. 브라우저 탭이 보일 때만 부르고, 내 동작 뒤에는 바로 다시 불러옴 | F7-2 "바로 바뀜"과 서버 부담 사이의 기준 |
| T7 | 메일 발송 | 개발 중에는 **Gmail SMTP**(앱 비밀번호). 운영용 수단은 T11과 함께 다시 정함 | Spring Mail(`JavaMailSender`) 하나로 만들고 설정만 바꿉니다. Gmail은 하루 발송 한도가 있어 운영용으로는 부족할 수 있습니다 |
| T8 | DB 스키마 관리 | **테이블은 `backend/db`의 SQL 파일로 만들고, JPA는 `ddl-auto=validate`로 검사만 함**(Flyway 쓰지 않음) (사용자 결정 2026-12-28. 처음 결정은 `ddl-auto=update`) | 생성 열·CHECK는 SQL에 직접 씁니다(erd.md 0-2). `create`·`create-drop`·`update`는 테이블을 바꾸므로 쓰지 않습니다. 테이블을 바꿀 때는 SQL 파일을 추가하고 백업 후 실행합니다 |
| T9 | 시간대 | **KST(Asia/Seoul)로 저장**. JVM, JDBC 연결, Hibernate를 모두 Asia/Seoul로 맞춤 | 세 곳 중 하나라도 다르면 9시간 차이가 생깁니다(8-3 설정). 판정은 `KstClock`에서만 합니다 |
| T10 | 접속한 동안 유지할 화면 상태 | **`sessionStorage`** | 새로 고침해도 남고, 탭을 닫으면 초기화되어 F10과 맞습니다 |
| T11 | 배포 환경 | `[확인 필요 T11]` 개발 후반에 결정 | T4(같은 도메인 여부), T7(운영 메일), 메일 링크 기준 주소에 영향이 있습니다 |
| T12 | 언어·버전·빌드 | **Java 21, Spring Boot 4.1.x 안정 버전, Gradle Groovy, Lombok / Next.js App Router, React, JavaScript, CSS, npm / DB 연동 단계에 MySQL 8 + Spring Data JPA** (사용자 결정 2026-12-24) | 코드 작성 규칙(클래스 구조, 문법, Lombok, 검증·예외)은 `CLAUDE.md` "개발 업무"를 따릅니다. 처음 계획의 TypeScript와 Java 17은 이 결정으로 바뀌었습니다 |

**기획 미결 질문 중 구현에 영향이 있는 것** (ui-spec 9-1)
- Q2(거절 사유 형식) → `AssignRequest.reject_reason` 열의 형식
- Q4(배정 제안 여러 명) → 업무 등록 요청 DTO
- Q5(버튼 숨김·비활성, 결정됨 2026-12-28) → `can*` 사용 방식
- Q7(거절 뒤 다시 요청) → 중복 요청 검사
- Q8(지명 응답 기한) → 예약 작업 추가 여부
- Q9(팀장 공백 중 초대 권한) → `TeamPermission`
- Q13·Q14(자기 지정의 기록·잠수 판정, 결정됨 2026-12-28: 기록 안 함·다시 활동으로 봄) → `ActivityLogService`, `AbsenceService`

---

## 10. 도입하지 않는 것

v1에 필요하지 않아서 쓰지 않습니다. 새 기술이 꼭 필요해지면 기존 방식으로 안 되는 이유를 설명하고 승인을 받습니다(CLAUDE.md 개발 업무).
- Redis, Kafka 등 메시지 큐, WebSocket·SSE 서버: 폴링과 MySQL로 충분합니다.
- MapStruct, ModelMapper 등 매핑 도구, 별도 Mapper 클래스: Service에서 getter와 생성자로 직접 변환합니다(3-1).
- QueryDSL: `findBy...` 쿼리 메서드와 필요한 경우의 `@Query`로 충분합니다.
- Service 인터페이스·Impl, 불필요한 추상 클래스·공통 제네릭 클래스, record, Builder, 복잡한 설계 패턴
- TypeScript, UI 라이브러리, 전역 상태 관리 라이브러리, 별도 HTTP 요청 라이브러리: JavaScript, CSS, React state, `fetch`로 충분합니다.
- spring-session(서버 세션 저장소): JWT를 쓰므로 필요 없습니다(T1·T2).
- Flyway 등 마이그레이션 도구: `backend/db`의 SQL 파일과 `ddl-auto=validate`로 관리합니다(T8).
- 별도 스케줄러 서버(Quartz 클러스터 등): `@Scheduled`와 DB 기한으로 충분합니다.
- 외부 로그인(OAuth): 소셜 로그인은 범위 밖입니다(prd 6장).
- 범위 밖 기능을 위한 저장소·서비스: 파일 저장소(첨부), 푸시 알림 등(prd 3-4, 6장)
