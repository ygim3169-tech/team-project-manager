package com.teamplan.common.dto;

import java.time.OffsetDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 오류 응답 (api-spec 0-4). fieldErrors는 400일 때만 채우고, 그 밖에는 빈 목록입니다.
 */
@Getter
@AllArgsConstructor
public class ErrorResponse {

    private String code;
    private String message;
    private List<FieldErrorDto> fieldErrors;
    private OffsetDateTime retryAfter;
}
