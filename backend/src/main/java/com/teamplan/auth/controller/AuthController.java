package com.teamplan.auth.controller;

import java.time.Duration;
import java.util.ArrayList;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.auth.dto.LoginRequest;
import com.teamplan.auth.dto.LoginResponse;
import com.teamplan.auth.dto.LoginResult;
import com.teamplan.auth.dto.MeResponse;
import com.teamplan.auth.dto.RefreshResult;
import com.teamplan.auth.dto.SignupRequest;
import com.teamplan.auth.dto.SignupResponse;
import com.teamplan.auth.service.AuthService;
import com.teamplan.common.controller.GlobalExceptionHandler;

import lombok.RequiredArgsConstructor;

/**
 * A-1 가입 → 201, A-2 로그인 → 200, A-3 재발급 → 200, A-4 로그아웃 → 204, A-5 내 정보 → 200
 * 가입·로그인·재발급·로그아웃은 Access 토큰 없이 부를 수 있고(SecurityConfig), 내 정보는 Access 토큰이 필요합니다.
 *
 * Refresh 토큰 쿠키 (api-spec 0-2, architecture T1): refresh_token, HttpOnly, Secure, SameSite=Strict, Path=/api/auth, 14일.
 * 쿠키는 재발급·로그아웃에만 쓰고, 다른 API의 인증은 Authorization: Bearer 헤더로만 합니다.
 */
@RestController
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    private static final String REFRESH_COOKIE_PATH = "/api/auth";

    private final AuthService authService;

    @Value("${teamplan.jwt.refresh-token-days}")
    private long refreshTokenDays;

    @Value("${teamplan.jwt.refresh-cookie-secure}")
    private boolean refreshCookieSecure;

    @PostMapping("/api/auth/signup")
    public ResponseEntity<SignupResponse> signup(@RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(request));
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        LoginResult result = authService.login(request);
        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.getRefreshToken()).toString())
                .body(result.getResponse());
    }

    /** 실패(쿠키 없음·만료·무효·이미 교체됨)하면 401 REFRESH_INVALID와 함께 쿠키를 지웁니다(api-spec A-3). */
    @PostMapping("/api/auth/refresh")
    public ResponseEntity<?> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        RefreshResult result;
        try {
            result = authService.refresh(refreshToken);
        } catch (ResponseStatusException ex) {
            return ResponseEntity.status(ex.getStatusCode())
                    .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
                    .body(GlobalExceptionHandler.errorBody(ex.getReason(), new ArrayList<>()));
        }
        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.getRefreshToken()).toString())
                .body(result.getResponse());
    }

    /** 쿠키가 없어도 204입니다. 화면은 메모리의 Access 토큰을 버립니다(api-spec A-4). */
    @PostMapping("/api/auth/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.status(HttpStatus.NO_CONTENT)
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
                .build();
    }

    /** jwt는 서명·발급자·만료 검사를 통과한 토큰입니다. sub가 회원 ID입니다. */
    @GetMapping("/api/auth/me")
    public ResponseEntity<MeResponse> getMe(@AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(authService.getMe(loginUserId));
    }

    private ResponseCookie refreshCookie(String value) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(Duration.ofDays(refreshTokenDays))
                .build();
    }

    private ResponseCookie expiredRefreshCookie() {
        return ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(0)
                .build();
    }
}
