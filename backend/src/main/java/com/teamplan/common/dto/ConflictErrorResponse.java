package com.teamplan.common.dto;

import java.time.OffsetDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 대상 사람을 함께 알려 주는 409 오류 응답. api-spec 0-4 형식에 details를 더합니다.
 */
@Getter
@AllArgsConstructor
public class ConflictErrorResponse {

    private String code;
    private String message;
    private List<FieldErrorDto> fieldErrors;
    private OffsetDateTime retryAfter;
    private ConflictDetails details;
}
