package com.teamplan.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 로그인 결과: 응답 본문(LoginResponse)과 쿠키로 줄 Refresh 토큰 원문.
 */
@Getter
@AllArgsConstructor
public class LoginResult {

    private LoginResponse response;
    private String refreshToken;
}
