package com.teamplan.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
 * B-2 PUT /api/me/last-team API 테스트 (api-spec B-2, 0-3). teamplan_test 사용.
 * 토큰을 직접 만들어 보내므로 LoggedInMockMvc는 쓰지 않습니다(토큰 없음 401도 확인하기 위해).
 * 회원: 1 김민지(팀 1 팀장, 삭제된 팀 3 ACTIVE) 2 이서준(팀 1 팀원) 6 한지우(팀 1 탈퇴) 7 오세린(팀 2, 팀 1 미참여)
 * 팀: 1 정상, 2 다른 팀, 3 삭제됨, 999 없음
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class MeApiTest {

    private static final String URL = "/api/me/last-team";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${teamplan.jwt.secret}")
    private String jwtSecret;

    @Value("${teamplan.jwt.issuer}")
    private String jwtIssuer;

    @Test
    void 팀원이_자기_팀을_저장하면_204이고_last_team_id가_바뀐다() throws Exception {
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":1}"))
                .andExpect(status().isNoContent());

        assertThat(lastTeamId(2L)).isEqualTo(1L);
    }

    @Test
    void teamId가_없으면_400_VALIDATION_FAILED_teamId_REQUIRED이고_저장되지_않는다() throws Exception {
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("teamId"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));

        assertThat(lastTeamId(2L)).isNull();
    }

    @Test
    void 본문이_없거나_teamId가_숫자가_아니면_400_VALIDATION_FAILED이고_저장되지_않는다() throws Exception {
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("teamId"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID_FORMAT"));

        assertThat(lastTeamId(2L)).isNull();
    }

    @Test
    void 없는_팀이나_참여한_적_없는_팀이면_404_NOT_FOUND이고_저장되지_않는다() throws Exception {
        // 팀 999는 없음, 팀 2는 이서준이 참여한 적 없음
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":2}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        assertThat(lastTeamId(2L)).isNull();
    }

    @Test
    void 삭제된_팀이거나_탈퇴한_팀이면_410_NOT_A_MEMBER이고_저장되지_않는다() throws Exception {
        // 팀 3은 삭제됨(이서준은 ACTIVE였음)
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":3}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
        // 한지우는 팀 1에서 LEFT
        mockMvc.perform(put(URL).header("Authorization", bearer("6"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":1}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertThat(lastTeamId(2L)).isNull();
        assertThat(lastTeamId(6L)).isNull();
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 서명은_맞지만_DB에_없는_회원이면_401_UNAUTHENTICATED() throws Exception {
        mockMvc.perform(put(URL).header("Authorization", bearer("999"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":1}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void 본문의_userId나_loginUserId는_무시하고_토큰의_회원만_바뀐다() throws Exception {
        String body = "{\"teamId\":1,\"userId\":1,\"loginUserId\":1,\"id\":1}";
        mockMvc.perform(put(URL).header("Authorization", bearer("2"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());

        assertThat(lastTeamId(2L)).isEqualTo(1L);
        assertThat(lastTeamId(1L)).isNull();
    }

    private Long lastTeamId(Long userId) {
        return jdbcTemplate.queryForObject("SELECT last_team_id FROM users WHERE id = ?", Long.class, userId);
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
