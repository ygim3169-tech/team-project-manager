package com.teamplan.common.dto;

import lombok.Getter;

/**
 * 오류 코드와 화면 문구 (api-spec 0-5, ui-spec 6장 E1~E7).
 * 지금 단계에서 쓰는 코드만 둡니다. 다른 코드는 해당 기능을 만들 때 추가합니다.
 * Service는 new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name())처럼 이름을 사유로 넣습니다.
 */
@Getter
public enum ErrorCode {
    VALIDATION_FAILED("입력값을 확인해 주세요."),
    UNAUTHENTICATED("다시 로그인해 주세요."),
    // 계정 (api-spec A-1, A-2, ui-spec A1·A2)
    INVALID_CREDENTIALS("이메일 또는 비밀번호가 맞지 않습니다."),
    REFRESH_INVALID("다시 로그인해 주세요."),
    EMAIL_TAKEN("이미 가입된 이메일입니다."),
    LOGIN_LOCKED("10분 뒤 다시 시도할 수 있습니다."),
    FORBIDDEN("이 작업을 할 권한이 없습니다."),
    NOT_FOUND("페이지를 찾을 수 없습니다."),
    NOT_A_MEMBER("이 팀에 더 이상 접근할 수 없습니다."),
    INTERNAL_ERROR("잠시 후 다시 시도해 주세요."),
    // 409: 이미 바뀐 대상에 동작 (ui-spec E6). 업무·담당 기능 단계에서 추가
    TASK_DELETED("삭제된 업무입니다."),
    VERSION_CONFLICT("다른 사람이 먼저 고쳤습니다. 최신 내용을 다시 불러옵니다."),
    ALREADY_ASSIGNEE("이미 담당자입니다."),
    DUPLICATE_PENDING("이미 대기 중인 요청이 있습니다."),
    ALREADY_HANDLED("이미 처리되었습니다."),
    REQUESTER_LEFT("요청한 팀원이 팀을 나갔습니다."),
    EXPIRED("응답 기한이 지났습니다.");

    private final String message;

    ErrorCode(String message) {
        this.message = message;
    }
}
