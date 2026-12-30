# 팀플랜 (TeamPlan)

대학생·부트캠프 수강생의 팀 프로젝트용 업무 분담·진행 관리 웹 서비스입니다. 지금은 기획·디자인 단계이고 실제 서비스 코드(서버·DB)는 없습니다. 사용자와는 한국어로 대화합니다.

## 문서와 기준

| 파일 | 역할 |
|---|---|
| `docs/idea.md` | 서비스 아이디어 |
| `docs/service-proposal.md` | 서비스의 목적과 방향 |
| `docs/prd.md` | v1(MVP) 범위·우선순위·구현 순서. 3-4 "이후에 추가할 기능", 6장 "범위 밖" |
| `docs/features.md` | 기능 요구사항(F1~F18, 선택 N1·N3) **및 서비스 정책·예외**: 0장 권한표, 시간 기준(KST, 마감 임박 3일 등), 기록 보존 |
| `docs/policies.md` | 이전 정책 문서. 담당 지정·투표·초대 규칙이 features.md와 달라 **적용하지 않습니다** (사용자 결정 2026-12-22) |
| `docs/development-plan.md` | 개발 순서(L1~L12, 인증은 맨 뒤), 현재 단계, 단계별 백엔드 작업, 인증 대신 쓰는 임시 데이터, 개발 결정 기록 |
| `docs/ui-spec.md` | 화면 구성, 화면별 정보·버튼, 사용자 흐름, 예외 화면. 9-1 미결 질문, 9-2 features.md에 반영할 사용자 결정 |
| `docs/design-guide.md` | 색, 글자, 간격, 모서리, 아이콘, 공통 요소, 화면별 적용, CSS 변수(10장) |
| `docs/architecture.md` | 시스템 설계: Next.js + Spring Boot · JPA + MySQL, 계층 역할, API, 로컬 연결. 9장 기술 결정(JWT, KST 저장, ddl-auto 등, 남은 것은 T11) |
| `docs/erd.md` | MySQL 테이블 설계: 열·자료형·제약·관계, 등록·수정·삭제 규칙. 테이블의 기준 문서 |
| `docs/api-spec.md` | REST API 명세: 화면별 API, 요청·응답 필드, 오류 코드, 권한·검증, 테이블 열 ↔ 필드 대응. API의 기준 문서 |
| `prototype/index.html`, `prototype/styles.css` | 브라우저로 바로 여는 프로토타입 |
| `design-captures/` | 참고 서비스 화면. 배치 원리만 참고하고 로고·아이콘·이미지·디자인 전체를 복제하지 않습니다 |

문서끼리 다르면 **features.md가 기준**입니다. prd.md, ui-spec.md, 프로토타입은 features.md를 따릅니다.

## 공통 규칙
- 작업 유형(기획 / 디자인 / 설계·개발)에 맞는 규칙을 적용하고, 시작 전에 관련 문서를 먼저 읽습니다.
- 중요한 결정은 사용자가 내립니다. 질문은 한 번에 하나씩, 선택지와 추천 이유를 함께 제시합니다.
  - 개발 업무에서는 질문할 대상을 "개발 업무 > 작업 범위와 의사결정"의 기준으로 한정합니다. 그 밖의 구현 선택은 규칙에 따라 직접 정합니다.
- 문서 간 내용이 충돌하면 임의로 정하지 말고 질문합니다.
- 확정된 기능·정책을 임의로 바꾸거나 추가하지 않습니다. 문서에 없는 정책이 필요하면 먼저 확인합니다.
- 사용자가 정한 내용은 `(사용자 결정 YYYY-MM-DD)`로, 미결 항목은 `[확인 필요 Qn]`으로 표시합니다.
- 한 문서를 바꾸면 관련 문서(기획 문서, ui-spec, design-guide, 프로토타입)에도 일관되게 반영합니다. 요청이 특정 파일로 범위를 정하면 그 범위를 지키고, 함께 고쳐야 할 곳을 알려 줍니다.

## 기획 업무
- 아이디어는 idea.md, 목적·방향은 service-proposal.md, MVP·개발 범위는 prd.md, 기능 요구사항과 정책·예외는 features.md를 기준으로 합니다.
- 나중으로 미룬 기능(prd.md 3-4, 6장: 댓글, 파일 첨부, 이메일·푸시 알림, 소셜 로그인)은 문서와 화면에 넣지 않습니다.

## 디자인 업무
- 기획 문서와 features.md 정책을 바탕으로, 화면·흐름은 ui-spec.md, 시각 규칙은 design-guide.md를 따릅니다.
- 방향: A "정돈된 작업대" + B의 가독성 요소 (사용자 결정 2026-12-22). 세부 값은 design-guide.md에만 둡니다.
- 핵심 원칙: 위쪽 고정 영역(상단바 → 탭 → 배너 → 도구줄), 열 고정 표, 상태는 색 + 아이콘 + 글자, 읽는 글자 13px 이상·대비 4.5:1 이상.
- design-guide.md에 없는 색·글자 크기·간격·컴포넌트를 쓰지 않습니다. 필요하면 사용자 승인 후 가이드에 먼저 추가합니다.
- 디자인을 바꾸면 design-guide.md, ui-spec.md, 프로토타입을 함께 맞춥니다.

## 프로토타입
- 순수 HTML + 별도 CSS. 상대 경로만 쓰고 외부 라이브러리·서버·DB 없이 파일을 바로 엽니다.
- 화면 전환은 CSS `:target`(`#home`, `#task-detail`, `#inbox` 등)으로 합니다.
- 예시 사용자는 이서준(팀원), 요청함만 팀장 김민지 화면입니다. 기준 날짜는 2026-12-22입니다.
- CSS 변수 이름은 design-guide.md 10장과 같게 유지합니다.
- `.wf-note`, `.examples`, `.proto-nav`, `.screen-label`은 프로토타입 전용 설명 요소입니다.
- 확인: headless Chrome으로 화면별 스크린샷을 찍어 봅니다 (`chrome --headless=new --screenshot=... "file:///.../prototype/index.html#home"`).

## 시스템 설계
- 요청하면 진행합니다. 범위는 prd.md(5장 구현 순서), 규칙은 features.md, 화면은 ui-spec.md, 모양은 design-guide.md, 구조는 architecture.md, 테이블은 erd.md, API는 api-spec.md를 따릅니다.
- 기술 스택은 Next.js + Spring Boot · Spring Data JPA + MySQL입니다(사용자 결정 2026-12-23). 세부 버전과 언어는 아래 "개발 업무 > 기술 스택"을 따릅니다. architecture.md 9장의 `[확인 필요 T11]`, erd.md 6장의 미결 항목처럼 정해지지 않은 결정은 먼저 사용자에게 확인합니다.
- F13 투표 엔진에는 서버 예약 작업(24시간 투표 마감, 12시간 잠수 감지, 배정 제안 24시간 미응답 퇴출)이 필요합니다. 시간 기준 전체는 features.md 0-2를 봅니다.
- 권한은 화면이 아니라 서버에서 검사합니다(features.md 0-1 권한표).

## 개발 업무
기능을 구현할 때 적용합니다. 기능·정책은 features.md, API는 api-spec.md, 테이블은 erd.md를 따르고, 이 장은 **어떻게 만드는지**만 정합니다. (사용자 결정 2026-12-24)

### 현재 작업 범위 (사용자 결정 2026-12-24, 2026-12-28 변경)
- 단계: `docs/development-plan.md`의 "현재 단계". L1(업무 등록 E-1·홈 D-2) 완료, L2~L7 API·화면은 메모리 저장으로 먼저 만들었고, L1.5에서 모두 MySQL·JPA로 바꿨습니다(2026-12-28). 테스트는 `teamplan_test`를 씁니다.
- 순서: 인증·팀 생성·초대는 L12 뒤로 미루고, 그동안 development-plan.md 2장의 임시 데이터로 대신합니다(사용자 결정 2026-12-28).
- 저장: L1.5부터 MySQL + Spring Data JPA를 씁니다. 그 뒤 단계는 처음부터 JPA로 만듭니다(사용자 결정 2026-12-28).
- 지금 사용자: Controller가 검증된 JWT의 sub를 `@AuthenticationPrincipal Jwt`로 읽어 Service에 넘깁니다. 요청 본문·주소의 사용자 ID로 "지금 사용자"를 정하지 않습니다. `teamplan.dev-user-id`는 없앴습니다(사용자 결정 2026-12-29).
- 서버 실행 안내: 사용자에게는 `./gradlew bootRun` 대신 IntelliJ에서 `TeamplanApplication` 실행(▶)으로 안내합니다.
- 작업 분담
  - AI: 프로젝트 구성, DTO, Controller, 데이터 모델, 임시 Repository, 목록 조회 기능, 프론트엔드, 업무 등록 Service의 핵심 메서드(`TaskService.createTask`)
  - 처음에는 `createTask` 본문을 사용자가 쓰기로 했으나, 사용자 요청으로 AI가 작성했습니다(사용자 결정 2026-12-24). 지금 사용자가 직접 구현하기로 지정한 메서드는 없습니다.
  - `TaskService.createTask`는 사용자 허락 없이 고치지 않습니다. L1.5의 `@Transactional` 추가는 허락됐고, L5 배정 제안 확장은 그 단계에서 허락을 받습니다(사용자 결정 2026-12-28). 코드 리뷰 R6(입력 검증을 `TaskService` 공통 메서드로 분리)·R10(주석)은 허락됐습니다(사용자 결정 2026-12-29).

### 기술 스택
- 백엔드: Java 21, Spring Boot 4.1.x의 안정 버전, Gradle Groovy, Lombok
- 프론트엔드: Next.js App Router, React, JavaScript, CSS, npm
- DB를 연동하는 단계: MySQL 8, Spring Data JPA
- `docs/architecture.md`와 위 기술이 충돌하면 적용하기 전에 알립니다.
- 현재 작업에 필요한 기술만 사용하고, 미래 기능을 미리 구현하지 않습니다.

### 패키지와 클래스 구조
- `controller`, `service`, `repository`, `dto`, `entity` 패키지로 구분합니다.
- **Controller**
  - `@RestController`와 `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` 중 필요한 어노테이션을 사용합니다.
  - `@PathVariable`, `@RequestParam`, `@RequestBody`로 요청을 받고, `ResponseEntity`와 `HttpStatus`로 명세에 맞는 응답을 반환합니다.
- **Service**
  - `@Service`를 붙인 일반 클래스로 작성하고, 비즈니스 로직은 Service에서 처리합니다.
  - Service 인터페이스와 Impl 클래스는 만들지 않습니다.
- **의존성 주입**: Controller와 Service에 `@RequiredArgsConstructor`를 붙이고 의존 객체를 `private final` 필드로 선언해 생성자 주입을 씁니다. 생성자를 중복 작성하거나 `@Autowired` 필드 주입을 쓰지 않습니다.
- **DTO**
  - 일반 class로 만들고 private 필드를 사용합니다.
  - 요청 DTO: `@Getter`, `@NoArgsConstructor`, 필요한 `@Setter`
  - 응답 DTO: `@Getter`, `@AllArgsConstructor`
  - getter, setter, 생성자를 Lombok과 중복 작성하지 않습니다.
- **데이터 모델**
  - 필드와 자료형은 erd.md와 api-spec.md를 확인해 정합니다.
  - 수정이 필요한 필드는 의미가 분명한 수정 메서드로 바꿉니다.
- **변환**: Service에서 getter와 `new` 생성자로 DTO와 데이터 모델을 직접 변환합니다. 별도 Mapper 클래스나 매핑 프레임워크는 기본적으로 쓰지 않습니다.

### Java 문법과 명명 규칙
- if/else, for, 향상된 for, 일반 메서드, 생성자, getter를 우선 사용합니다.
- 컬렉션은 `ArrayList`와 `List`를 기본으로 하고, 필요할 때 `HashMap`과 `HashSet`을 씁니다.
- 정해진 상태값은 필요할 때 enum으로 표현합니다.
- 람다식과 Stream은 코드가 단순해질 때만 씁니다. 복잡한 체이닝이나 중첩된 람다 대신 조건문과 반복문을 우선합니다.
- 불필요한 추상 클래스, 인터페이스, 제네릭 공통 클래스, record, Builder는 만들지 않습니다.
- Lombok은 `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@RequiredArgsConstructor`를 용도에 맞게 사용합니다.
- 이름: 클래스 PascalCase, 변수·메서드 camelCase, 패키지 소문자, 상수 UPPER_SNAKE_CASE. 이름은 기능을 설명하도록 짓습니다.

### Repository와 데이터 저장
- **DB 연동 전**
  - `@Repository` 일반 클래스에 `ArrayList`를 두고, add와 반복문으로 저장과 조회를 구현합니다.
  - 테스트 데이터는 서버에만 두고, 같은 저장소를 공유합니다.
- **JPA 연동 단계: Entity**
  - `@Entity`, `@Id`를 사용합니다. 자동 증가 PK로 설계한 경우 `@GeneratedValue(strategy = GenerationType.IDENTITY)`를 씁니다.
  - `@Getter`, `@NoArgsConstructor`를 사용합니다. 필요한 매개변수 생성자나 수정 메서드는 엔티티의 필드와 ID 생성 방식에 맞춰 작성합니다.
  - 엔티티 전체에 `@Setter`나 `@Data`를 일괄 적용하지 않습니다.
- **JPA 연동 단계: Repository**
  - `JpaRepository<Entity, ID 타입>`을 상속하는 인터페이스로 작성합니다. ID 타입은 erd.md와 맞추고, BIGINT 식별자는 `Long`을 씁니다.
  - `save`, `findAll`, `findById`, `deleteById`와 필요한 `findBy...` 쿼리 메서드를 우선 사용합니다.
- **수정**
  - 필요한 경우 Service 메서드에 `@Transactional`을 붙입니다. 엔티티를 조회한 뒤 수정 메서드를 호출해서 변경 감지로 반영합니다.
  - `jakarta.transaction.Transactional`을 import합니다.
- DB 관계의 자바 매핑 방식은 erd.md와 정책에 맞춰 연동 단계에서 정합니다.
- 실제 데이터가 있는 DB의 테이블·데이터를 임의로 삭제하거나 초기화하지 않습니다.

### 검증과 예외 처리
- 요청 필드의 필수 여부, 길이, 숫자 범위는 명세에 맞게 `@Valid`, `@NotBlank`, `@NotNull`, `@Size`, `@Min`, `@Max` 등을 필요한 경우에만 씁니다.
- 권한(features.md 0-1), 팀 소속, 자료의 존재 여부, 비즈니스 규칙은 Service에서 검사합니다.
- 검증이 끝나기 전에 데이터를 저장하거나 수정하지 않습니다.
- 조회 실패를 성공 응답의 null로 처리하지 않습니다.
- 실패한 요청은 명세에 정한 상태 코드와 오류 응답을 반환합니다.
  - 간단한 비즈니스 오류는 `org.springframework.web.server.ResponseStatusException`과 `HttpStatus`로 전달합니다.
  - 공통 오류 JSON 형식이 명세에 있을 때만, 하나의 `@RestControllerAdvice`와 필요한 `@ExceptionHandler`를 씁니다.

### 프론트엔드
- 기존 HTML과 CSS 디자인(prototype, design-guide.md)을 유지하면서 React 컴포넌트로 구현합니다.
- `useState`, `useEffect`, 이벤트 처리, `fetch`를 우선 사용합니다.
- 실제 API 응답을 표시하고, 실패한 응답을 성공한 것처럼 처리하지 않습니다.
- 추가 UI 라이브러리, 전역 상태 관리 라이브러리, 별도 HTTP 요청 라이브러리를 임의로 도입하지 않습니다.

### 작업 범위와 의사결정
- 관련 기획·디자인·설계 문서를 읽고, 선택된 기능만 구현합니다.
- Redis, Kafka, MapStruct, ModelMapper, QueryDSL, 복잡한 설계 패턴은 현재 요구사항에 필요하지 않으면 사용하지 않고, 도입 여부를 질문하지도 않습니다.
- 변수명, 파일명, 기존 기술 안에서의 구현 방법은 이 장의 규칙에 따라 직접 정합니다.
- 다음 경우에만 이유와 영향 범위를 설명하고, 중요한 질문을 한 번에 하나씩 합니다.
  - 기능, 정책, API, DB 구조, 기술 스택을 바꿔야 할 때
  - 구현에 필수인 정보가 부족할 때
- 새로운 기술이 꼭 필요하면 기존 방식으로 해결할 수 없는 이유를 설명하고 승인을 받습니다.
- 사용자가 직접 구현한다고 지정한 메서드는 완성하거나 수정하지 않습니다.
- 기획에서 결정한 기능이나 정책 자체는 바꾸지 않습니다.
- 작업이 끝나면 변경한 파일, 실제 검증 결과, 검증하지 못한 사항을 알립니다.
