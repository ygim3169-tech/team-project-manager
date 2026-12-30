package com.teamplan.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 재발급 결과: 응답 본문(RefreshResponse)과 쿠키로 줄 새 Refresh 토큰 원문.
 */
@Getter
@AllArgsConstructor
public class RefreshResult {

    private RefreshResponse response;
    private String refreshToken;
}
