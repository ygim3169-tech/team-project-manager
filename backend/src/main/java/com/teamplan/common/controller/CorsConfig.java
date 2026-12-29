package com.teamplan.common.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS 설정 (architecture 8-2, T4).
 * 화면(Next.js)이 NEXT_PUBLIC_API_BASE_URL로 백엔드를 직접 부르므로,
 * application.yaml의 teamplan.cors.allowed-origin 한 곳만 허용합니다.
 * 허용 메서드는 지금 쓰는 API에 맞춥니다: 조회 GET, 등록·처리 POST, 수정·상태 변경 PATCH, 삭제·취소 DELETE (사용자 결정 2026-12-28).
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Value("${teamplan.cors.allowed-origin}")
    private String allowedOrigin;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigin)
                .allowedMethods("GET", "POST", "PATCH", "DELETE")
                .allowedHeaders("Content-Type");
    }
}
