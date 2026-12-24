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

## 시스템 설계·개발
- 요청하면 진행합니다. 범위는 prd.md(5장 구현 순서), 규칙은 features.md, 화면은 ui-spec.md, 모양은 design-guide.md, 구조는 architecture.md, 테이블은 erd.md, API는 api-spec.md를 따릅니다.
- 기술 스택은 Next.js + Spring Boot · Spring Data JPA + MySQL입니다(사용자 결정 2026-12-23). architecture.md 9장의 `[확인 필요 T11]`, erd.md 6장의 미결 항목처럼 정해지지 않은 결정은 먼저 사용자에게 확인합니다.
- F13 투표 엔진에는 서버 예약 작업(24시간 투표 마감, 12시간 잠수 감지, 배정 제안 24시간 미응답 퇴출)이 필요합니다. 시간 기준 전체는 features.md 0-2를 봅니다.
- 권한은 화면이 아니라 서버에서 검사합니다(features.md 0-1 권한표).
