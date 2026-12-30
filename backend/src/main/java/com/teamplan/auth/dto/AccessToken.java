package com.teamplan.auth.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 발급한 Access 토큰과 만료 시각. AccessTokenService가 AuthService에 돌려줍니다.
 */
@Getter
@AllArgsConstructor
public class AccessToken {

    private String value;
    private OffsetDateTime expiresAt;
}
