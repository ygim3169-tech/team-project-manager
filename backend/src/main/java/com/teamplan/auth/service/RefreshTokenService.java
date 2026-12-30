package com.teamplan.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.auth.dto.IssuedRefreshToken;
import com.teamplan.auth.entity.RefreshToken;
import com.teamplan.auth.repository.RefreshTokenRepository;
import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.service.KstClock;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * Refresh 토큰 발급·교체·무효화 (api-spec A-2·A-3·A-4, erd A2, architecture T1·T2).
 * - 원문: 32바이트 난수(URL-safe Base64). 쿠키로만 주고 DB에는 SHA-256 해시만 저장합니다.
 * - 재발급할 때마다 받은 토큰을 무효로 하고 새 토큰을 만듭니다(교체 방식).
 * - 이미 교체·로그아웃된 토큰이 다시 오면 탈취로 보고 그 사람의 토큰을 모두 무효로 합니다.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final KstClock kstClock;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${teamplan.jwt.refresh-token-days}")
    private long refreshTokenDays;

    /** 로그인할 때 새 토큰을 만듭니다. */
    @Transactional
    public String issue(Long userId) {
        return createToken(userId, kstClock.now());
    }

    /**
     * A-3 재발급: 받은 토큰을 무효로 하고 같은 사람의 새 토큰을 만듭니다.
     * 없음·만료·이미 무효 → 401 REFRESH_INVALID. 이미 무효인 토큰이면 그 사람의 토큰을 모두 무효로 합니다.
     * 무효 처리는 오류 응답을 보낼 때도 저장해야 하므로, 이 메서드가 던지는 오류로는 되돌리지 않습니다.
     */
    @Transactional(dontRollbackOn = ResponseStatusException.class)
    public IssuedRefreshToken rotate(String rawToken) {
        LocalDateTime now = kstClock.now();
        RefreshToken token = findByRaw(rawToken);
        if (token == null) {
            throw invalid();
        }
        if (token.isRevoked()) {
            revokeAllOf(token.getUserId(), now);
            throw invalid();
        }
        if (token.isExpired(now)) {
            token.revoke(now);
            throw invalid();
        }
        token.revoke(now);
        String newToken = createToken(token.getUserId(), now);
        return new IssuedRefreshToken(token.getUserId(), newToken);
    }

    /** A-4 로그아웃: 그 기기의 토큰만 무효로 합니다. 없거나 이미 무효여도 오류로 보지 않습니다. */
    @Transactional
    public void revoke(String rawToken) {
        RefreshToken token = findByRaw(rawToken);
        if (token != null) {
            token.revoke(kstClock.now());
        }
    }

    private String createToken(Long userId, LocalDateTime now) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokenRepository.save(new RefreshToken(userId, hash(rawToken), now.plusDays(refreshTokenDays), now));
        return rawToken;
    }

    private void revokeAllOf(Long userId, LocalDateTime now) {
        List<RefreshToken> activeTokens = refreshTokenRepository.findByUserIdAndRevokedAtIsNull(userId);
        for (RefreshToken activeToken : activeTokens) {
            activeToken.revoke(now);
        }
    }

    private RefreshToken findByRaw(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return null;
        }
        return refreshTokenRepository.findByTokenHash(hash(rawToken));
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, ErrorCode.REFRESH_INVALID.name());
    }

    /** SHA-256 해시를 64자 16진수로 (erd A2 token_hash CHAR(64)) */
    private String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256을 쓸 수 없습니다.", ex);
        }
    }
}
