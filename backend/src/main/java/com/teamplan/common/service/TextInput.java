package com.teamplan.common.service;

/**
 * 글자 입력의 공통 규칙 (api-spec 0-6, features 0-5).
 * 모든 Service가 이 두 메서드로 입력을 정리하고 길이를 셉니다(코드 리뷰 R6, 사용자 결정 2026-12-29).
 */
public final class TextInput {

    private TextInput() {
    }

    /** 앞뒤 공백(전각 공백 포함)을 지웁니다. 비었거나 공백만 있으면 null(입력하지 않은 것)을 돌려줍니다. */
    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed;
    }

    /** 글자 수. 한글·영문·이모지 모두 한 글자를 1자로 셉니다. */
    public static int countChars(String value) {
        return value.codePointCount(0, value.length());
    }
}
