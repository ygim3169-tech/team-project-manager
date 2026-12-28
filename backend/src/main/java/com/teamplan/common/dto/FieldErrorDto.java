package com.teamplan.common.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 입력란 하나의 오류 (api-spec 0-4 fieldErrors[]).
 * code: REQUIRED / TOO_LONG / TOO_SHORT / INVALID_FORMAT / OUT_OF_RANGE / PAST_DATE / NOT_A_TEAM_MEMBER / NOT_ALLOWED_TARGET
 */
@Getter
@AllArgsConstructor
public class FieldErrorDto {

    private String field;
    private String code;
    private String message;
}
