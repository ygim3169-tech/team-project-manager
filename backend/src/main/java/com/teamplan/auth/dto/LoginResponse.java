package com.teamplan.auth.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 로그인 응답 (api-spec A-2 Response 200).
 * accessToken은 화면이 메모리에만 두고 Authorization: Bearer 헤더로 보냅니다(architecture 7장).
 */
@Getter
@AllArgsConstructor
public class LoginResponse {

    private String accessToken;
    private OffsetDateTime accessTokenExpiresAt;
    private MeResponse me;
}
