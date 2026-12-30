package com.teamplan.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * 업무·화면 API 테스트용: 모든 MockMvc 요청을 "로그인한 상태"(검증된 JWT)로 보냅니다.
 * 토큰의 sub(지금 사용자)는 테스트 전용 설정 test.login-user-id이고, 없으면 2(이서준)입니다.
 * 예: @SpringBootTest(properties = "test.login-user-id=1")이면 김민지(팀장)로 요청합니다.
 * 토큰 발급·검증 자체는 AuthApiTest가 실제 토큰으로 확인합니다.
 * 사용: 테스트 클래스에 @Import(LoggedInMockMvc.class)
 */
@TestConfiguration
public class LoggedInMockMvc {

    @Bean
    public MockMvcBuilderCustomizer loggedInDefaultRequest(@Value("${test.login-user-id:2}") String loginUserId) {
        return builder -> builder.defaultRequest(get("/").with(jwt().jwt(token -> token.subject(loginUserId))));
    }
}
