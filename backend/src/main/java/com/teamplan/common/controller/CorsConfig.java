package com.teamplan.common.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * CORS 설정 (architecture 8-2, T4).
 * 화면(Next.js)이 NEXT_PUBLIC_API_BASE_URL로 백엔드를 직접 부르므로,
 * application.yaml의 teamplan.cors.allowed-origin 한 곳만 허용합니다.
 * 허용 메서드는 지금 쓰는 API에 맞춥니다: 조회 GET, 등록·처리 POST, 수정·상태 변경 PATCH, 삭제·취소 DELETE (사용자 결정 2026-12-28).
 * 허용 헤더는 JSON 본문(Content-Type)과 Access 토큰(Authorization)뿐입니다.
 * credentials(쿠키)는 Refresh 토큰 쿠키(Path=/api/auth)를 로그인·재발급·로그아웃에서 주고받으려고 허용합니다(T4, 사용자 결정 2026-12-29).
 * 허용 출처가 하나로 정해져 있어서 다른 사이트는 쿠키를 실어 보낼 수 없습니다.
 * 로그인 검사보다 먼저 적용되도록 SecurityConfig의 cors()가 이 설정을 씁니다. 그래서 401 응답에도 CORS 헤더가 붙어 화면이 오류를 읽을 수 있습니다.
 */
@Configuration
public class CorsConfig {

    @Value("${teamplan.cors.allowed-origin}")
    private String allowedOrigin;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        List<String> origins = new ArrayList<>();
        origins.add(allowedOrigin);

        List<String> methods = new ArrayList<>();
        methods.add("GET");
        methods.add("POST");
        methods.add("PATCH");
        methods.add("DELETE");

        List<String> headers = new ArrayList<>();
        headers.add("Content-Type");
        headers.add("Authorization");

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(methods);
        config.setAllowedHeaders(headers);
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
