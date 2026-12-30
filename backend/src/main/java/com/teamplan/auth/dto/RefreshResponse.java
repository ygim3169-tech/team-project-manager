package com.teamplan.auth.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Access 토큰 재발급 응답 (api-spec A-3 Response 200). 새 Refresh 토큰은 쿠키로만 줍니다.
 */
@Getter
@AllArgsConstructor
public class RefreshResponse {

    private String accessToken;
    private OffsetDateTime accessTokenExpiresAt;
}
