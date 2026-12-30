package com.teamplan.auth.service;

import java.time.Instant;
import java.time.OffsetDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.teamplan.auth.dto.AccessToken;
import com.teamplan.common.service.KstClock;

import lombok.RequiredArgsConstructor;

/**
 * Access 토큰(JWT, HS256)을 발급합니다(api-spec 0-2, architecture T1).
 * 클레임은 iss(발급자), sub(회원 ID), iat(발급 시각), exp(만료 시각)만 넣습니다.
 * 관리자·팀 역할 같은 권한 클레임은 넣지 않습니다. 팀 권한은 요청마다 DB로 검사합니다(features 0-1).
 * 검증 규칙은 SecurityConfig.jwtDecoder에 있습니다.
 */
@Service
@RequiredArgsConstructor
public class AccessTokenService {

    private final JwtEncoder jwtEncoder;
    private final KstClock kstClock;

    @Value("${teamplan.jwt.issuer}")
    private String issuer;

    @Value("${teamplan.jwt.access-token-minutes}")
    private long accessTokenMinutes;

    public AccessToken issue(Long userId) {
        OffsetDateTime issuedAt = kstClock.nowWithOffset();
        OffsetDateTime expiresAt = issuedAt.plusMinutes(accessTokenMinutes);
        Instant issuedInstant = issuedAt.toInstant();
        Instant expiresInstant = expiresAt.toInstant();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(userId))
                .issuedAt(issuedInstant)
                .expiresAt(expiresInstant)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, expiresAt);
    }
}
