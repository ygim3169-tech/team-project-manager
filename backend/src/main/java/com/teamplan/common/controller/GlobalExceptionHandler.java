package com.teamplan.common.controller;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.teamplan.common.dto.ConflictDetails;
import com.teamplan.common.dto.ConflictErrorResponse;
import com.teamplan.common.dto.ConflictWithUsersException;
import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.ErrorResponse;
import com.teamplan.common.dto.FieldErrorDto;
import com.teamplan.common.dto.RetryAfterException;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.task.entity.Task;

import tools.jackson.core.JacksonException;

/**
 * 모든 오류를 api-spec 0-4 형식 {code, message, fieldErrors, retryAfter}로 바꿉니다.
 * 프로젝트에 하나만 둡니다(architecture 5-3).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Service가 던진 입력란 오류 → 400 + fieldErrors */
    @ExceptionHandler(ValidationFailedException.class)
    public ResponseEntity<ErrorResponse> handleValidationFailed(ValidationFailedException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(errorBody(ErrorCode.VALIDATION_FAILED.name(), ex.getFieldErrors()));
    }

    /** Service가 던진 오류 → 상태 코드 그대로, 사유(reason)가 오류 코드 */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatus(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(errorBody(ex.getReason(), new ArrayList<>()));
    }

    /** Service가 다시 시도할 시각과 함께 던진 오류(429 LOGIN_LOCKED) → retryAfter를 채웁니다(api-spec 0-4). */
    @ExceptionHandler(RetryAfterException.class)
    public ResponseEntity<ErrorResponse> handleRetryAfter(RetryAfterException ex) {
        ErrorResponse base = errorBody(ex.getReason(), new ArrayList<>());
        ErrorResponse body = new ErrorResponse(base.getCode(), base.getMessage(), base.getFieldErrors(), ex.getRetryAfter());
        return ResponseEntity.status(ex.getStatusCode()).body(body);
    }

    /** Service가 대상 사람과 함께 던진 409 → details.userIds를 덧붙입니다(api-spec E-6). */
    @ExceptionHandler(ConflictWithUsersException.class)
    public ResponseEntity<ConflictErrorResponse> handleConflictWithUsers(ConflictWithUsersException ex) {
        ErrorResponse base = errorBody(ex.getErrorCode().name(), new ArrayList<>());
        ConflictErrorResponse body = new ConflictErrorResponse(base.getCode(), base.getMessage(),
                base.getFieldErrors(), null, new ConflictDetails(ex.getUserIds()));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    /**
     * 낙관적 잠금(@Version, erd 0-2) 충돌: 같은 행을 다른 요청이 먼저 바꿈 → 409 (api-spec 0-10, 사용자 결정 2026-12-29)
     * 업무(task)면 VERSION_CONFLICT(화면이 최신 내용을 다시 불러옴), 담당 요청·배정 등이면 ALREADY_HANDLED.
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        ErrorCode code = ErrorCode.ALREADY_HANDLED;
        if (Task.class.getName().equals(ex.getPersistentClassName())) {
            code = ErrorCode.VERSION_CONFLICT;
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorBody(code.name(), new ArrayList<>()));
    }

    /**
     * DB 잠금 충돌(교착 상태, 잠금 대기 시간 초과): 같은 업무를 다른 요청이 동시에 바꾸는 중이었음 → 409 VERSION_CONFLICT.
     * 예: 같은 업무에 [내가 맡기]와 승인이 동시에 들어오면, 둘 다 담당 배정을 넣고 업무 상태를 다시 계산하려다 MySQL이 한쪽을 취소합니다.
     * 취소된 쪽은 아무것도 저장되지 않았으므로, 화면이 최신 상태를 다시 불러오게 합니다(api-spec 0-10, 사용자 결정 2026-12-29).
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleLockFailure(PessimisticLockingFailureException ex) {
        log.warn("동시 요청으로 DB 잠금 충돌: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(errorBody(ErrorCode.VERSION_CONFLICT.name(), new ArrayList<>()));
    }

    /** 요청 본문을 읽지 못함(JSON 문법 오류, 날짜가 아닌 마감일 등) → 400 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex) {
        List<FieldErrorDto> fieldErrors = new ArrayList<>();
        String field = findJsonFieldName(ex);
        if (field != null) {
            fieldErrors.add(new FieldErrorDto(field, "INVALID_FORMAT", "형식이 올바르지 않습니다."));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(errorBody(ErrorCode.VALIDATION_FAILED.name(), fieldErrors));
    }

    /** 주소의 값이 숫자가 아님(예: others=abc) → 400 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        List<FieldErrorDto> fieldErrors = new ArrayList<>();
        fieldErrors.add(new FieldErrorDto(ex.getName(), "INVALID_FORMAT", "형식이 올바르지 않습니다."));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(errorBody(ErrorCode.VALIDATION_FAILED.name(), fieldErrors));
    }

    /** 없는 주소 → 404 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(errorBody(ErrorCode.NOT_FOUND.name(), new ArrayList<>()));
    }

    /**
     * 그 밖의 오류 → 500 INTERNAL_ERROR.
     * 단, Spring이 정한 요청 오류(허용하지 않는 메서드, 잘못된 Content-Type 등)는 그 상태 코드를 그대로 둡니다.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleOther(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse springError) {
            HttpStatusCode status = springError.getStatusCode();
            if (status.is4xxClientError()) {
                return ResponseEntity.status(status)
                        .body(errorBody(ErrorCode.VALIDATION_FAILED.name(), new ArrayList<>()));
            }
        }
        log.error("처리하지 못한 오류", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorBody(ErrorCode.INTERNAL_ERROR.name(), new ArrayList<>()));
    }

    /** 오류 코드 이름으로 화면 문구를 찾아 응답 본문을 만듭니다. 로그인 검사 오류(SecurityConfig)도 이 메서드로 만듭니다. */
    public static ErrorResponse errorBody(String code, List<FieldErrorDto> fieldErrors) {
        String message = ErrorCode.INTERNAL_ERROR.getMessage();
        for (ErrorCode errorCode : ErrorCode.values()) {
            if (errorCode.name().equals(code)) {
                message = errorCode.getMessage();
            }
        }
        return new ErrorResponse(code, message, fieldErrors, null);
    }

    /** JSON을 읽다 실패한 입력란 이름(예: dueDate). 알 수 없으면 null */
    private String findJsonFieldName(HttpMessageNotReadableException ex) {
        Throwable cause = ex.getCause();
        while (cause != null) {
            if (cause instanceof JacksonException jacksonError) {
                List<JacksonException.Reference> path = jacksonError.getPath();
                if (!path.isEmpty()) {
                    return path.get(path.size() - 1).getPropertyName();
                }
                return null;
            }
            cause = cause.getCause();
        }
        return null;
    }
}
