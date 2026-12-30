---
name: review-service
description: 프로젝트의 Service 코드와 서비스 정책을 비교해 개선할 문제를 찾습니다.
disable-model-invocation: true
---

# Service 코드 리뷰

검토대상: $ARGUMENTS

입력한 기능또는 메서드에 해당하는 실제 Service를 찾아서 검토합니다.
검토대상이 지정되지않았거단 대상을 찾을 수 없다면
어떤 기능을 검토할지 먼저 확인합니다


1.CLAUDE.md와 관련 API 명세, 서비스 정책을 확인합니다.
2.실제 Service와 연결된 Repository, DTO를 읽습니다.
3.검증 조건, 데이터 처리 순서, 예외 처리, 불필요한 중복을 확인합니다.
4.실제 문제가 있는 파일과 메서드, 근거, 개선 방향을 설명합니다.
5.확인되지 않은 문제는 확정된 오류로 설명하지 않습니다.

결과를 보고하기전에 같은 skill폴더의
[review-template.md]을 읽습니다
해당 문서의 항목과 제목을 맞춰 검토결과를 답변으로 작성합니다
코드와 데이터베이스는 수정하지 않습니다.