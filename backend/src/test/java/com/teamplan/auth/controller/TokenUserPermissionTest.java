package com.teamplan.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Base64;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 업무 API가 "지금 사용자"를 검증된 토큰의 sub에서만 얻는지 확인합니다.
 * 가상 데이터 회원은 비밀번호가 없어 로그인할 수 없으므로, 서버와 같은 서명 키·발급자로 토큰을 직접 만듭니다.
 * 회원: 1 김민지(팀 1 팀장) 2 이서준(팀원) 6 한지우(팀 1 탈퇴) 7 오세린(팀 1 미참여)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class TokenUserPermissionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${teamplan.jwt.secret}")
    private String jwtSecret;

    @Value("${teamplan.jwt.issuer}")
    private String jwtIssuer;

    @Test
    void 같은_API도_토큰의_회원에_따라_팀_소속과_역할대로_결과가_다르다() throws Exception {
        // 요청함(D-6 C4)은 팀장만 볼 수 있습니다.
        mockMvc.perform(get("/api/teams/1/inbox").header("Authorization", bearer("1")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/teams/1/inbox").header("Authorization", bearer("2")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/teams/1/inbox").header("Authorization", bearer("6")))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
        mockMvc.perform(get("/api/teams/1/inbox").header("Authorization", bearer("7")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 서명은_맞지만_DB에_없는_회원이면_401() throws Exception {
        mockMvc.perform(get("/api/teams/1/home").header("Authorization", bearer("999")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void 요청_본문의_사용자_ID나_권한은_무시하고_토큰의_회원으로_등록한다() throws Exception {
        String body = "{\"title\":\"본문 사용자 무시 확인\",\"userId\":1,\"loginUserId\":1,\"createdBy\":1,"
                + "\"role\":\"LEADER\"}";
        mockMvc.perform(post("/api/teams/1/tasks").header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        Long createdBy = jdbcTemplate.queryForObject(
                "SELECT created_by FROM task WHERE title = '본문 사용자 무시 확인'", Long.class);
        assertThat(createdBy).isEqualTo(2L);

        // 본문에 팀장이라고 적어도 팀원은 요청함을 볼 수 없습니다.
        mockMvc.perform(get("/api/teams/1/inbox").header("Authorization", bearer("2")))
                .andExpect(status().isForbidden());
    }

    private String bearer(String userId) {
        byte[] key = Base64.getDecoder().decode(jwtSecret);
        NimbusJwtEncoder encoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtIssuer).subject(userId).issuedAt(now).expiresAt(now.plusSeconds(600)).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
