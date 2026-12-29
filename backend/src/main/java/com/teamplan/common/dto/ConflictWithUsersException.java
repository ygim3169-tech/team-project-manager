package com.teamplan.common.dto;

import java.util.List;

import lombok.Getter;

/**
 * 어떤 사람 때문에 409가 났는지 함께 알려야 할 때 Service가 던집니다(api-spec E-6).
 */
@Getter
public class ConflictWithUsersException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<Long> userIds;

    public ConflictWithUsersException(ErrorCode errorCode, List<Long> userIds) {
        super(errorCode.name());
        this.errorCode = errorCode;
        this.userIds = userIds;
    }
}
