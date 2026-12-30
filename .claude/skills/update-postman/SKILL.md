---
name: update-postman
description: API 개발 후 Postman Collection json 파일수정
disable-model-invocation: false
---

# Postman Collection 갱신

갱신할 API: $ARGUMENTS

## 목적
API 테스트의 편리성을 위해, API를 만든 뒤 Postman Collection json 파일을 수정하고 테스트를 진행합니다.

## 대상 파일
- `postman/teamplan.postman_collection.json` (Postman Collection v2.1 형식)
- 파일이 없으면 새로 만듭니다.

## 진행 순서
1. 갱신할 API를 정합니다.
   - $ARGUMENTS의 API 번호(예: E-1), 주소, 기능 이름으로 찾습니다.
   - 입력이 없거나 찾을 수 없으면, 어떤 API를 갱신할지 먼저 확인합니다.
2. 기준을 확인합니다.
   - 요청·응답 필드, 오류 코드: `docs/api-spec.md`
   - 실제 주소와 받는 값: 그 API의 Controller와 요청 DTO
   - 명세와 실제 코드가 다르면 파일을 고치기 전에 알립니다.
3. Collection을 수정합니다.
   - 폴더는 api-spec의 영역(A. 인증, D. 팀 화면 조회, E. 업무, F. 담당 …)으로 나눕니다.
   - 요청 이름은 `E-1 업무 등록`처럼 API 번호와 이름으로 짓습니다.
   - 같은 이름의 요청이 있으면 새로 추가하지 않고 그 요청을 고칩니다.
   - 주소는 `{{baseUrl}}`을 쓰고, ID는 `{{teamId}}`, `{{taskId}}`처럼 Collection 변수로 둡니다.
   - 성공 응답 예시 1개와, 명세에 있는 주요 실패 예시(400, 403, 404, 409 등)를 함께 넣습니다.
   - 실제 비밀번호, 토큰, 개인 정보는 파일에 적지 않습니다. 필요한 값은 변수로 비워 둡니다.
   - 아래 "변수", "로그인과 토큰", "날짜", "ID 넘기기", "결과 검사" 규칙을 따릅니다.

## 변수 (Collection 변수)
| 변수 | 기본값 | 쓰임 |
|---|---|---|
| baseUrl | `http://localhost:8080` | 모든 요청 주소 |
| leaderEmail | `minji@example.com` | 팀장 김민지(팀 1) 로그인 |
| memberEmail | `seojun@example.com` | 팀원 이서준(팀 1) 로그인 |
| devPassword | (비워 둠) | 실습용 비밀번호. 사용자가 Postman에서 직접 넣습니다 |
| leaderToken, memberToken | (비워 둠) | 로그인 응답 스크립트가 채웁니다 |
| teamId | `1` | 기본 팀 |
| taskId | `1` | 기존 업무. 업무를 새로 등록하면 그 ID로 바뀝니다 |
| offerId, requestId | (비워 둠) | 생성 응답 스크립트가 채웁니다 |
| dueDate | (비워 둠) | 날짜 스크립트가 채웁니다 |

- 404 확인은 팀 2(미참여 팀), 410 확인은 팀 3(삭제된 팀)으로 합니다(`backend/db/03_insert_dev_data.sql`).
- 변수 기본값은 개발용 가상 데이터를 다시 확인해서 정합니다.

## 로그인과 토큰 (규칙 2)
- `A. 인증` 폴더에 로그인 요청을 두 개 둡니다.
  - `A-2 로그인 (팀장)`: `{{leaderEmail}}` / `{{devPassword}}` → 응답의 `accessToken`을 `leaderToken`에 저장
  - `A-2 로그인 (팀원)`: `{{memberEmail}}` / `{{devPassword}}` → 응답의 `accessToken`을 `memberToken`에 저장
- 요청마다 api-spec의 권한에 맞는 토큰을 붙입니다.
  - 팀장만 되는 API(예: E-6, F-3, F-4, F-5, F-6): `Authorization: Bearer {{leaderToken}}`
  - 팀원이 하는 API(예: F-1, F-2, E-7, E-8): `Authorization: Bearer {{memberToken}}`
  - 누구나 되는 API: `{{memberToken}}`을 기본으로 씁니다.
- 권한 실패(403) 예시는 일부러 다른 쪽 토큰을 붙인 요청으로 따로 만듭니다.
- 요청 설명에 어떤 토큰을 쓰는지 적습니다. Access 토큰은 30분 뒤 만료되므로 401이 나면 로그인을 다시 보내라고 적습니다.

## 날짜 (규칙 1)
- 서버는 실제 오늘 날짜(KST, `KstClock.today()`)로 마감일을 검사합니다. 프로토타입의 기준 날짜 2026-12-22나 api-spec 예시 날짜를 그대로 쓰면 400 `PAST_DATE`가 납니다.
- 마감일을 보내는 요청은 Pre-request 스크립트에서 KST 오늘 + 7일을 `YYYY-MM-DD`로 계산해 `dueDate` 변수에 넣고, 본문에는 `"dueDate": "{{dueDate}}"`를 씁니다.
- `PAST_DATE` 실패 예시는 Pre-request 스크립트로 KST 어제 날짜를 계산해 씁니다.

## ID 넘기기 (규칙 3)
- 새 자료를 만드는 요청은 Post-response 스크립트에서 응답의 ID를 변수에 저장합니다.
  - E-1 업무 등록: `task.taskId` → `taskId`
  - E-6 배정 제안 보내기: `offers[0].offerId` → `offerId`
  - F-1 담당 요청: 응답의 요청 ID → `requestId`
- 응답 필드 이름은 api-spec과 실제 응답 DTO에서 확인한 뒤 적습니다.
- 앞 요청의 ID가 필요한 요청은 설명에 보내는 순서를 적습니다. 예: E-1 → E-6(팀장) → E-7(팀원)

## 결과 검사 (규칙 4)
- 모든 요청에 Post-response 스크립트로 기대하는 상태 코드를 검사합니다. 예: `pm.test("201 Created", () => pm.response.to.have.status(201));`
- 실패 예시 요청은 api-spec의 상태 코드와 `code`(예: `VALIDATION_FAILED`, `FORBIDDEN`)를 함께 검사합니다.
- 성공 요청은 api-spec의 필수 필드가 응답에 있는지 1~2개 검사합니다.
- 폴더 안의 요청은 Collection Runner로 위에서부터 차례대로 돌릴 수 있게 순서를 맞춥니다: 로그인 → 생성 → 조회·처리 → 실패 예시.
4. 파일을 확인합니다.
   - 수정한 파일이 올바른 JSON인지 확인합니다.
   - 다른 API의 요청을 지우거나 바꾸지 않았는지 확인합니다.
5. 테스트를 안내합니다.
   - 서버는 IntelliJ에서 `TeamplanApplication` 실행(▶)으로 켜도록 안내합니다.
   - Postman에서 파일을 가져오는 방법(Import), `devPassword` 변수를 넣는 방법, 요청을 보내는 순서를 알려 줍니다(로그인 → 대상 API).
   - 서버는 `teamplan_dev`를 쓰므로, Postman으로 보낸 등록·삭제·승인은 화면 데이터에 그대로 남는다고 알립니다.
   - 데이터를 바꾸는 요청(POST, PATCH, DELETE)은 사용자 허락 없이 직접 보내지 않습니다.

## 지키는 것
- 백엔드·프론트엔드 코드와 데이터베이스는 수정하지 않습니다.
- 작업이 끝나면 바뀐 요청 목록, 확인한 결과, 확인하지 못한 사항을 알립니다.
