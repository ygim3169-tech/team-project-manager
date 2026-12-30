package com.teamplan.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.json.JsonMapper;

/**
 * Access 토큰 재발급(A-3)과 로그아웃(A-4). Refresh 토큰은 refresh_token 쿠키로 주고받습니다.
 * DB에는 SHA-256 해시만 있고, 재발급할 때마다 새 토큰으로 바뀝니다(erd A2 교체 방식).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class RefreshTokenApiTest {

    private static final String PASSWORD = "teamplan2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 쿠키로_Access_토큰을_다시_받고_Refresh_토큰은_새_것으로_바뀐다() throws Exception {
        String firstRefresh = signupAndLogin("refresh@example.com");

        // DB에는 원문이 아닌 64자 해시만 있습니다.
        String storedHash = jdbcTemplate.queryForObject(
                "SELECT r.token_hash FROM refresh_token r JOIN users u ON u.id = r.user_id"
                        + " WHERE u.email = 'refresh@example.com'", String.class);
        assertThat(storedHash).hasSize(64).isNotEqualTo(firstRefresh);

        MvcResult result = mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", firstRefresh)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.accessTokenExpiresAt").isString())
                .andExpect(header().string("Set-Cookie", containsString("refresh_token=")))
                .andReturn();
        String secondRefresh = refreshCookieValue(result);
        assertThat(secondRefresh).isNotEmpty().isNotEqualTo(firstRefresh);

        // 새로 받은 Access 토큰으로 API를 부를 수 있습니다.
        String accessToken = jsonMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("refresh@example.com"));

        // 새 토큰으로 다시 재발급할 수 있습니다.
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", secondRefresh)))
                .andExpect(status().isOk());
    }

    @Test
    void 이미_교체된_토큰이_다시_오면_탈취로_보고_그_사람의_토큰을_모두_무효로_한다() throws Exception {
        String firstRefresh = signupAndLogin("reuse@example.com");
        MvcResult result = mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", firstRefresh)))
                .andExpect(status().isOk())
                .andReturn();
        String secondRefresh = refreshCookieValue(result);

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", firstRefresh)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        // 정상 기기가 가진 최신 토큰도 무효가 됩니다.
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", secondRefresh)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"));
    }

    @Test
    void 쿠키가_없거나_모르는_토큰이면_401_REFRESH_INVALID와_쿠키_삭제() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"))
                .andExpect(jsonPath("$.message").value("다시 로그인해 주세요."))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", "unknown-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"));
    }

    @Test
    void 만료된_토큰은_401() throws Exception {
        String refresh = signupAndLogin("expired@example.com");
        jdbcTemplate.update("UPDATE refresh_token SET expires_at = NOW() - INTERVAL 1 MINUTE");
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", refresh)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_INVALID"));
    }

    @Test
    void 로그아웃하면_204와_쿠키_삭제_그_뒤_재발급은_401() throws Exception {
        String refresh = signupAndLogin("logout@example.com");
        mockMvc.perform(post("/api/auth/logout").cookie(new Cookie("refresh_token", refresh)))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        Integer revoked = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_token WHERE revoked_at IS NOT NULL", Integer.class);
        assertThat(revoked).isEqualTo(1);

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", refresh)))
                .andExpect(status().isUnauthorized());
        // 쿠키가 없어도 로그아웃은 성공입니다.
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void 재발급과_로그아웃에_만료된_Access_토큰_헤더가_있어도_쿠키로_처리한다() throws Exception {
        String refresh = signupAndLogin("header@example.com");
        mockMvc.perform(post("/api/auth/refresh").header("Authorization", "Bearer expired.token.value")
                        .cookie(new Cookie("refresh_token", refresh)))
                .andExpect(status().isOk());
    }

    private String signupAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"displayName\":\"재발급\"}"))
                .andExpect(status().isCreated());
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return refreshCookieValue(result);
    }

    private String refreshCookieValue(MvcResult result) {
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        String first = setCookie.split(";")[0];
        return first.substring("refresh_token=".length());
    }
}
