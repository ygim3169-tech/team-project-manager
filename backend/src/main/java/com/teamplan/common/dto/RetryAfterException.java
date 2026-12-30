package com.teamplan.common.dto;

import java.time.OffsetDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import lombok.Getter;

/**
 * 오류 코드와 함께 "다시 시도할 수 있는 시각"(api-spec 0-4 retryAfter)을 전달합니다.
 * 429 LOGIN_LOCKED에 씁니다. ResponseStatusException은 시각을 담을 수 없어서 따로 둡니다.
 *
 * 사용 예
 *   throw new RetryAfterException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.LOGIN_LOCKED, lockedUntil);
 */
@Getter
public class RetryAfterException extends ResponseStatusException {

    private final OffsetDateTime retryAfter;

    public RetryAfterException(HttpStatus status, ErrorCode errorCode, OffsetDateTime retryAfter) {
        super(status, errorCode.name());
        this.retryAfter = retryAfter;
    }
}
