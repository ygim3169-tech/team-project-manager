package com.teamplan.common.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.ErrorResponse;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * 로그인 검사 설정 (api-spec 0-2, architecture T1~T4).
 *
 * - 인증: Authorization: Bearer <Access 토큰> 헤더만 받습니다. 세션·폼 로그인·HTTP Basic은 쓰지 않습니다(Stateless).
 *   Refresh 토큰 쿠키는 재발급(A-3)·로그아웃(A-4)에서만 AuthController가 직접 읽고, 다른 API의 인증에는 쓰지 않습니다.
 * - 토큰: HS256 JWT. 서명, 발급자(iss), 만료(exp)를 검사하고 iss·sub·iat·exp가 모두 있어야 합니다.
 * - CSRF: 끕니다(T3). API 인증은 헤더라 다른 사이트가 흉내 낼 수 없고, 쿠키를 쓰는 재발급·로그아웃은 SameSite=Strict 쿠키로 막습니다.
 * - 로그인 없이 부를 수 있는 API: 명세의 권한이 "없음" 또는 "Refresh 쿠키"인 가입(A-1)·로그인(A-2)·재발급(A-3)·로그아웃(A-4)뿐입니다.
 *   나머지는 모두 Access 토큰이 필요합니다.
 * - 토큰의 클레임으로 권한(ROLE·SCOPE)을 만들지 않습니다. 팀 권한은 Service가 DB로 검사합니다(features 0-1).
 * - 오류는 api-spec 0-4 형식으로 줍니다: 토큰 없음·무효·만료 → 401 UNAUTHENTICATED
 */
@Configuration
public class SecurityConfig {

    /** HS256 서명 키의 최소 길이(256비트) */
    private static final int MIN_SECRET_BYTES = 32;

    private static final String SIGNUP_PATH = "/api/auth/signup";
    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String REFRESH_PATH = "/api/auth/refresh";
    private static final String LOGOUT_PATH = "/api/auth/logout";

    @Value("${teamplan.jwt.secret}")
    private String jwtSecret;

    @Value("${teamplan.jwt.issuer}")
    private String jwtIssuer;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder, JsonMapper jsonMapper)
            throws Exception {
        http
                .cors(Customizer.withDefaults())   // CorsConfig.corsConfigurationSource
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                .authorizeHttpRequests(auth -> auth
                        // 오류 응답을 만드는 내부 이동(/error)이 401로 덮이지 않게 합니다.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, SIGNUP_PATH, LOGIN_PATH, REFRESH_PATH, LOGOUT_PATH).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(bearerTokenResolver())
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                // 권한은 비워 둡니다(scope 클레임이 있어도 SCOPE_ 권한을 만들지 않음).
                                .jwtAuthenticationConverter(token ->
                                        new JwtAuthenticationToken(token, new ArrayList<>(), token.getSubject())))
                        .authenticationEntryPoint((request, response, ex) ->
                                writeError(response, jsonMapper, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((request, response, ex) ->
                                writeError(response, jsonMapper, HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, ex) ->
                                writeError(response, jsonMapper, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((request, response, ex) ->
                                writeError(response, jsonMapper, HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN)));
        return http.build();
    }

    /**
     * Authorization 헤더에서만 토큰을 읽습니다(주소의 access_token 등은 받지 않음).
     * 가입·로그인·재발급·로그아웃 요청에는 이전 토큰이 남아 있어도 읽지 않아서, 만료된 토큰 때문에 401이 되지 않게 합니다.
     */
    private BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();
        return request -> {
            if (isPublicAuthRequest(request)) {
                return null;
            }
            return headerResolver.resolve(request);
        };
    }

    private boolean isPublicAuthRequest(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean post = HttpMethod.POST.matches(request.getMethod());
        return post && (path.equals(SIGNUP_PATH) || path.equals(LOGIN_PATH)
                || path.equals(REFRESH_PATH) || path.equals(LOGOUT_PATH));
    }

    /** 비밀번호 저장·비교 (erd A1 password_hash) */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Access 토큰 발급 (AccessTokenService) */
    @Bean
    public JwtEncoder jwtEncoder() {
        return NimbusJwtEncoder.withSecretKey(signingKey()).algorithm(MacAlgorithm.HS256).build();
    }

    /** Access 토큰 검증: HS256 서명만 받고, 만료·발급자·필수 클레임을 검사합니다. */
    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                // exp·nbf 시각(허용 오차 60초)과 iss가 설정값과 같은지
                JwtValidators.createDefaultWithIssuer(jwtIssuer),
                // 위 검사는 exp가 없으면 통과시키므로 필수 클레임을 따로 확인합니다.
                new JwtClaimValidator<Object>(JwtClaimNames.EXP, exp -> exp != null),
                new JwtClaimValidator<Object>(JwtClaimNames.IAT, iat -> iat != null),
                // sub = 회원 ID(양의 정수)
                new JwtClaimValidator<Object>(JwtClaimNames.SUB,
                        sub -> sub instanceof String text && text.matches("[1-9][0-9]{0,18}")));
        decoder.setJwtValidator(validator);
        return decoder;
    }

    /** application.yaml의 teamplan.jwt.secret(Base64)을 HS256 키로 바꿉니다. 오류 문구에 키 값은 넣지 않습니다. */
    private SecretKey signingKey() {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(jwtSecret.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("teamplan.jwt.secret은 Base64 문자열이어야 합니다.");
        }
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("teamplan.jwt.secret은 32바이트 이상이어야 합니다.");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    /** 로그인 검사에서 막힌 요청의 오류 응답 (api-spec 0-4). 토큰 내용이나 실패 원인은 적지 않습니다. */
    private void writeError(HttpServletResponse response, JsonMapper jsonMapper, HttpStatus status, ErrorCode errorCode)
            throws IOException {
        ErrorResponse body = GlobalExceptionHandler.errorBody(errorCode.name(), new ArrayList<>());
        response.setStatus(status.value());
        if (status == HttpStatus.UNAUTHORIZED) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(jsonMapper.writeValueAsString(body));
    }
}
