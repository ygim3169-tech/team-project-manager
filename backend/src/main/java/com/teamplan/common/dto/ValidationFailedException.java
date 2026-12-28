package com.teamplan.common.dto;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import lombok.Getter;

/**
 * 400 VALIDATION_FAILED와 입력란별 오류를 함께 전달합니다(architecture 5-3).
 * ResponseStatusException은 입력란별 오류를 담을 수 없어서 이 클래스 하나만 둡니다.
 *
 * 사용 예
 *   throw new ValidationFailedException("dueDate", "PAST_DATE", "오늘 이후 날짜를 골라 주세요.");
 *
 *   List<FieldErrorDto> errors = new ArrayList<>();
 *   errors.add(new FieldErrorDto("title", "REQUIRED", "제목을 입력해 주세요."));
 *   if (!errors.isEmpty()) { throw new ValidationFailedException(errors); }
 */
@Getter
public class ValidationFailedException extends ResponseStatusException {

    private final List<FieldErrorDto> fieldErrors;

    public ValidationFailedException(List<FieldErrorDto> fieldErrors) {
        super(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED.name());
        this.fieldErrors = new ArrayList<>(fieldErrors);
    }

    public ValidationFailedException(String field, String code, String message) {
        super(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED.name());
        this.fieldErrors = new ArrayList<>();
        this.fieldErrors.add(new FieldErrorDto(field, code, message));
    }
}
