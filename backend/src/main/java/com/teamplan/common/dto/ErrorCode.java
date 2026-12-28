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
    FORBIDDEN("이 작업을 할 권한이 없습니다."),
    NOT_FOUND("페이지를 찾을 수 없습니다."),
    NOT_A_MEMBER("이 팀에 더 이상 접근할 수 없습니다."),
    INTERNAL_ERROR("잠시 후 다시 시도해 주세요.");

    private final String message;

    ErrorCode(String message) {
        this.message = message;
    }
}
