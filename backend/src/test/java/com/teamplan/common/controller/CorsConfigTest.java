package com.teamplan.common.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.teamplan.support.LoggedInMockMvc;

/**
 * CORS 설정 확인 (architecture 8-2, T4).
 * 허용 출처는 application.yaml의 teamplan.cors.allowed-origin(http://localhost:3000) 하나입니다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(LoggedInMockMvc.class)
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class CorsConfigTest {

    private static final String ALLOWED_ORIGIN = "http://localhost:3000";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 허용한_출처의_목록_조회에는_허용_헤더를_붙인다() throws Exception {
        mockMvc.perform(get("/api/teams/1/home").header("Origin", ALLOWED_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
    }

    @Test
    void 허용한_출처의_업무_등록_사전_요청을_허용한다() throws Exception {
        mockMvc.perform(options("/api/teams/1/tasks")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Methods", "GET,POST,PATCH,DELETE"));
    }

    @Test
    void 브라우저가_다른_출처로_보는_127_0_0_1은_거부한다() throws Exception {
        mockMvc.perform(get("/api/teams/1/home").header("Origin", "http://127.0.0.1:3000"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void 다른_출처의_사전_요청을_거부한다() throws Exception {
        mockMvc.perform(options("/api/teams/1/tasks")
                        .header("Origin", "http://example.com")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void 수정과_삭제_사전_요청을_허용한다() throws Exception {
        mockMvc.perform(options("/api/teams/1/tasks/1")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
        mockMvc.perform(options("/api/teams/1/tasks/1")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "PATCH"))
                .andExpect(status().isOk());
    }

    @Test
    void 허용하지_않은_메서드의_사전_요청을_거부한다() throws Exception {
        mockMvc.perform(options("/api/teams/1/tasks")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "PUT"))
                .andExpect(status().isForbidden());
    }
    @Test
    void Authorization_헤더를_담은_사전_요청을_허용하고_Refresh_쿠키를_위해_credentials를_허용한다() throws Exception {
        mockMvc.perform(options("/api/auth/me")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Headers", "authorization, content-type"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void 허용하지_않은_헤더의_사전_요청을_거부한다() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "x-custom-header"))
                .andExpect(status().isForbidden());
    }
}
