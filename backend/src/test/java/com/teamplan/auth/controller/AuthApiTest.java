package com.teamplan.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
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
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 가입(A-1)·로그인(A-2)·내 정보(A-5)와 Access 토큰 검사.
 * 실제로 발급한 토큰과, 테스트에서 일부러 잘못 만든 토큰을 Authorization: Bearer 헤더로 보냅니다.
 * 가상 데이터 회원(1~8)은 비밀번호가 없어서('!NO_LOGIN') 로그인할 수 없으므로, 테스트마다 새로 가입해서 씁니다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class AuthApiTest {

    private static final String PASSWORD = "teamplan2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${teamplan.jwt.secret}")
    private String jwtSecret;

    @Value("${teamplan.jwt.issuer}")
    private String jwtIssuer;

    // ----- A-1 가입 -----

    @Test
    void 가입하면_201이고_이메일은_소문자로_비밀번호는_BCrypt로_저장한다() throws Exception {
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody("  New.User@Example.COM ", PASSWORD, " 새회원 ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.email").value("new.user@example.com"))
                .andExpect(jsonPath("$.displayName").value("새회원"))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.verificationMailSent").value(false))
                .andExpect(jsonPath("$.pendingInviteSaved").value(false))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String hash = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM users WHERE email = 'new.user@example.com'", String.class);
        assertThat(hash).startsWith("$2").isNotEqualTo(PASSWORD).doesNotContain(PASSWORD);
    }

    @Test
    void 가입_요청에_권한_필드를_넣어도_팀이나_관리자_권한이_생기지_않는다() throws Exception {
        String body = "{\"email\":\"role@example.com\",\"password\":\"" + PASSWORD + "\",\"displayName\":\"권한시도\","
                + "\"role\":\"ADMIN\",\"teamId\":1,\"leader\":true,\"emailVerified\":true}";
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailVerified").value(false));

        Integer memberRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM team_member m JOIN users u ON u.id = m.user_id WHERE u.email = 'role@example.com'",
                Integer.class);
        assertThat(memberRows).isZero();

        String token = signupAndLogin("role2@example.com");
        // 토큰에는 iss·sub·iat·exp만 있고 권한 클레임은 없습니다.
        JsonNode claims = readClaims(token);
        assertThat(claims.propertyNames()).containsExactlyInAnyOrder("iss", "sub", "iat", "exp");
    }

    @Test
    void 가입_입력이_규칙에_맞지_않으면_400과_입력란별_오류() throws Exception {
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody("not-an-email", "short1", "가")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)))
                .andExpect(jsonPath("$.fieldErrors[*].code",
                        containsInAnyOrder("INVALID_FORMAT", "TOO_SHORT", "TOO_SHORT")));

        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody("a@example.com", "onlyletters", "이름")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("password"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID_FORMAT"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("숫자를 1자 이상 포함해 주세요."));

        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"   \",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].code", containsInAnyOrder("REQUIRED", "REQUIRED", "REQUIRED")));
    }

    @Test
    void 이미_가입된_이메일은_대소문자가_달라도_409_EMAIL_TAKEN() throws Exception {
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody("SeoJun@Example.com", PASSWORD, "다른이름")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"))
                .andExpect(jsonPath("$.message").value("이미 가입된 이메일입니다."));
    }

    // ----- A-2 로그인 -----

    @Test
    void 로그인하면_HS256_Access_토큰과_내_정보를_본문으로_주고_Refresh_토큰은_쿠키로_준다() throws Exception {
        Long userId = signup("login@example.com");

        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("LOGIN@example.com", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.startsWith("refresh_token="),
                        org.hamcrest.Matchers.containsString("Path=/api/auth"),
                        org.hamcrest.Matchers.containsString("Max-Age=1209600"),
                        org.hamcrest.Matchers.containsString("Secure"),
                        org.hamcrest.Matchers.containsString("HttpOnly"),
                        org.hamcrest.Matchers.containsString("SameSite=Strict"))))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.accessTokenExpiresAt").isString())
                .andExpect(jsonPath("$.me.userId").value(userId))
                .andExpect(jsonPath("$.me.email").value("login@example.com"))
                .andExpect(jsonPath("$.me.emailVerified").value(false))
                .andExpect(jsonPath("$.me.lastTeamId").value(nullValue()))
                .andExpect(jsonPath("$.me.password").doesNotExist())
                .andReturn();

        String token = jsonMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
        JsonNode header = readPart(token, 0);
        JsonNode claims = readClaims(token);
        assertThat(header.get("alg").asString()).isEqualTo("HS256");
        assertThat(claims.get("iss").asString()).isEqualTo(jwtIssuer);
        assertThat(claims.get("sub").asString()).isEqualTo(String.valueOf(userId));
        // 유효시간 30분 (api-spec 0-2)
        assertThat(claims.get("exp").asLong() - claims.get("iat").asLong()).isEqualTo(30 * 60);
    }

    @Test
    void 비밀번호가_틀리거나_없는_이메일이면_같은_401_INVALID_CREDENTIALS() throws Exception {
        signup("wrong@example.com");
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("wrong@example.com", "teamplan2027")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("이메일 또는 비밀번호가 맞지 않습니다."));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("nobody@example.com", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        // 가상 데이터 회원은 비밀번호가 없어서 로그인할 수 없습니다.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("seojun@example.com", "!NO_LOGIN")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void 로그인_빈_값은_400() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("email", "password")));
    }

    @Test
    void 다섯_번_연속_실패하면_10분_잠기고_맞는_비밀번호도_429() throws Exception {
        signup("lock@example.com");
        for (int i = 1; i <= 4; i++) {
            mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("lock@example.com", "wrongpass" + i)))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("lock@example.com", "wrongpass5")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED"))
                .andExpect(jsonPath("$.retryAfter").isString());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("lock@example.com", PASSWORD)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED"));

        Integer count = jdbcTemplate.queryForObject(
                "SELECT failed_login_count FROM users WHERE email = 'lock@example.com'", Integer.class);
        assertThat(count).isZero();
    }

    @Test
    void 성공하면_실패_횟수를_0으로_되돌린다() throws Exception {
        signup("reset@example.com");
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("reset@example.com", "wrongpass1")))
                .andExpect(status().isUnauthorized());
        Integer before = jdbcTemplate.queryForObject(
                "SELECT failed_login_count FROM users WHERE email = 'reset@example.com'", Integer.class);
        assertThat(before).isEqualTo(1);

        login("reset@example.com");
        Integer after = jdbcTemplate.queryForObject(
                "SELECT failed_login_count FROM users WHERE email = 'reset@example.com'", Integer.class);
        assertThat(after).isZero();
    }

    @Test
    void 로그인_요청에_만료된_토큰_헤더가_남아_있어도_로그인된다() throws Exception {
        signup("stale@example.com");
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer not.a.valid-token")
                        .content(loginBody("stale@example.com", PASSWORD)))
                .andExpect(status().isOk());
    }

    // ----- A-5 내 정보와 토큰 검사 -----

    @Test
    void 발급한_토큰으로_내_정보를_조회한다() throws Exception {
        Long userId = signup("me@example.com");
        String token = login("me@example.com");
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId))
                .andExpect(jsonPath("$.displayName").value("테스트회원"))
                .andExpect(jsonPath("$.lastTeamLost").value(false))
                .andExpect(jsonPath("$.pendingInviteTeamName").value(nullValue()))
                .andExpect(jsonPath("$.serverTime").isString());
    }

    @Test
    void 토큰이_없으면_401_UNAUTHENTICATED() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("다시 로그인해 주세요."))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
        mockMvc.perform(get("/api/teams/1/home"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void 로그인하지_않은_요청의_401에도_CORS_헤더를_붙여_화면이_오류를_읽게_한다() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Origin", "http://localhost:3000"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    @Test
    void 새로_가입한_회원의_토큰으로_팀_API를_부르면_팀원이_아니라서_404() throws Exception {
        signup("team@example.com");
        String token = login("team@example.com");
        // 토큰의 sub(새 회원)로 팀 소속을 검사합니다. 가입만으로는 어느 팀에도 속하지 않습니다.
        mockMvc.perform(get("/api/teams/1/home").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 서명이_틀리거나_다른_키로_만든_토큰은_401() throws Exception {
        signup("sign@example.com");
        String token = login("sign@example.com");
        String[] parts = token.split("\\.");
        char last = parts[2].charAt(0);
        String tampered = parts[0] + "." + parts[1] + "." + (last == 'A' ? 'B' : 'A') + parts[2].substring(1);
        expectUnauthorized(tampered);

        byte[] otherKey = "another-secret-key-for-test-0123456789".getBytes(StandardCharsets.UTF_8);
        expectUnauthorized(encode(otherKey, jwtIssuer, "2", Instant.now(), Instant.now().plusSeconds(600)));
    }

    @Test
    void 발급자가_다르거나_만료됐거나_필수_클레임이_없는_토큰은_401() throws Exception {
        byte[] key = Base64.getDecoder().decode(jwtSecret);
        Instant now = Instant.now();
        // 같은 키로 서명했어도 발급자가 다르면 거부
        expectUnauthorized(encode(key, "someone-else", "2", now, now.plusSeconds(600)));
        // 만료 (허용 오차 60초보다 오래 지남)
        expectUnauthorized(encode(key, jwtIssuer, "2", now.minusSeconds(3600), now.minusSeconds(120)));
        // exp 없음
        expectUnauthorized(encode(key, jwtIssuer, "2", now, null));
        // sub 없음
        expectUnauthorized(encode(key, jwtIssuer, null, now, now.plusSeconds(600)));
        // sub가 회원 ID 형식이 아님
        expectUnauthorized(encode(key, jwtIssuer, "admin", now, now.plusSeconds(600)));
        // 서명 없는 토큰(alg=none)
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"iss\":\"" + jwtIssuer + "\",\"sub\":\"2\",\"iat\":" + now.getEpochSecond()
                        + ",\"exp\":" + now.plusSeconds(600).getEpochSecond() + "}").getBytes(StandardCharsets.UTF_8));
        expectUnauthorized(header + "." + payload + ".");
        // 같은 키·발급자로 제대로 만든 토큰은 통과 (위 검사가 키 문제로 실패한 것이 아님을 확인)
        mockMvc.perform(get("/api/auth/me").header("Authorization",
                        "Bearer " + encode(key, jwtIssuer, "2", now, now.plusSeconds(600))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(2));
    }

    @Test
    void 주소의_access_token은_받지_않는다() throws Exception {
        signup("query@example.com");
        String token = login("query@example.com");
        mockMvc.perform(get("/api/auth/me").param("access_token", token))
                .andExpect(status().isUnauthorized());
    }

    // ----- 도우미 -----

    private void expectUnauthorized(String token) throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.userId").doesNotExist())
                .andExpect(content().string(not(org.hamcrest.Matchers.containsString(token))));
    }

    private String encode(byte[] key, String issuer, String subject, Instant issuedAt, Instant expiresAt) {
        NimbusJwtEncoder encoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder().issuer(issuer).issuedAt(issuedAt);
        if (subject != null) {
            claims.subject(subject);
        }
        if (expiresAt != null) {
            claims.expiresAt(expiresAt);
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    private Long signup(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(email, PASSWORD, "테스트회원")))
                .andExpect(status().isCreated())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("userId").asLong();
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
    }

    private String signupAndLogin(String email) throws Exception {
        signup(email);
        return login(email);
    }

    private JsonNode readClaims(String token) {
        return readPart(token, 1);
    }

    private JsonNode readPart(String token, int index) {
        String part = token.split("\\.")[index];
        return jsonMapper.readTree(new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8));
    }

    private String signupBody(String email, String password, String displayName) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"displayName\":\"" + displayName + "\"}";
    }

    private String loginBody(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }
}
