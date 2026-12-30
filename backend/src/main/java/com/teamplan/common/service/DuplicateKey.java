package com.teamplan.common.service;

import java.sql.SQLException;

import org.springframework.dao.DataIntegrityViolationException;

/**
 * DB의 UNIQUE 제약 위반인지 확인합니다 (erd 0-2 조건부 UNIQUE).
 * 같은 요청이 거의 동시에 두 번 들어오면 둘 다 Service의 사전 검사를 통과할 수 있고, 그때 DB가 늦은 쪽을 막습니다.
 * 그 오류가 어느 UNIQUE 키 때문인지 확인해서 알맞은 409로 바꿀 때 씁니다(api-spec 0-10, 사용자 결정 2026-12-29).
 * 다른 원인의 DB 오류(외래 키 등)는 false라서 그대로 500으로 남습니다.
 */
public final class DuplicateKey {

    /** MySQL 오류 번호: Duplicate entry */
    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private DuplicateKey() {
    }

    /** keyName: 02_create_tables.sql의 UNIQUE 키 이름(예: uk_assign_request_pending) */
    public static boolean isViolated(DataIntegrityViolationException ex, String keyName) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof SQLException sqlError) {
                String message = sqlError.getMessage();
                return sqlError.getErrorCode() == MYSQL_DUPLICATE_ENTRY && message != null && message.contains(keyName);
            }
            cause = cause.getCause();
        }
        return false;
    }
}
