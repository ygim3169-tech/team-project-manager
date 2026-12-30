package com.teamplan.auth.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.auth.dto.AccessToken;
import com.teamplan.auth.dto.IssuedRefreshToken;
import com.teamplan.auth.dto.LoginRequest;
import com.teamplan.auth.dto.LoginResponse;
import com.teamplan.auth.dto.LoginResult;
import com.teamplan.auth.dto.MeResponse;
import com.teamplan.auth.dto.RefreshResponse;
import com.teamplan.auth.dto.RefreshResult;
import com.teamplan.auth.dto.SignupRequest;
import com.teamplan.auth.dto.SignupResponse;
import com.teamplan.auth.entity.User;
import com.teamplan.auth.repository.UserRepository;
import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.FieldErrorDto;
import com.teamplan.common.dto.RetryAfterException;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TextInput;
import com.teamplan.team.entity.Team;
import com.teamplan.team.entity.TeamMember;
import com.teamplan.team.repository.TeamMemberRepository;
import com.teamplan.team.repository.TeamRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * 가입(A-1), 로그인(A-2), Access 토큰 재발급(A-3), 로그아웃(A-4), 내 정보(A-5).
 * 비밀번호는 BCrypt로만 저장·비교하고, 원문과 해시를 응답이나 로그에 남기지 않습니다.
 * 가입은 일반 회원 계정만 만듭니다. 팀 소속·팀장·관리자 같은 권한은 주지 않습니다.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    /** 5번 연속 실패하면 10분 잠금 (features F1-2, api-spec A-2) */
    private static final int MAX_LOGIN_FAILURES = 5;
    private static final int LOCK_MINUTES = 10;

    /** api-spec 0-6 */
    private static final int EMAIL_MAX = 255;
    private static final int PASSWORD_MIN = 8;
    private static final int PASSWORD_MAX = 100;
    private static final int DISPLAY_NAME_MIN = 2;
    private static final int DISPLAY_NAME_MAX = 20;

    /** BCrypt는 앞의 72바이트만 비교에 씁니다. 더 긴 비밀번호는 Spring Security가 거부합니다. */
    private static final int BCRYPT_MAX_BYTES = 72;

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern HAS_LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern HAS_DIGIT = Pattern.compile("[0-9]");

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;
    private final KstClock kstClock;

    /** 없는 이메일로 로그인할 때도 BCrypt 비교를 한 번 해서, 응답 시간으로 가입 여부가 드러나지 않게 합니다. */
    private String dummyPasswordHash;

    // ----- A-1 가입 -----

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        // 1. 입력 정리와 검증 (api-spec 0-6). 앞뒤 공백을 지우고, 이메일은 소문자로 바꿉니다.
        String email = normalizeEmail(request.getEmail());
        String password = TextInput.trimToNull(request.getPassword());
        String displayName = TextInput.trimToNull(request.getDisplayName());

        List<FieldErrorDto> errors = new ArrayList<>();
        if (email == null) {
            errors.add(new FieldErrorDto("email", "REQUIRED", "이메일을 입력해 주세요."));
        } else if (TextInput.countChars(email) > EMAIL_MAX || !EMAIL_PATTERN.matcher(email).matches()) {
            errors.add(new FieldErrorDto("email", "INVALID_FORMAT", "이메일 형식이 올바르지 않습니다."));
        }
        FieldErrorDto passwordError = checkPassword(password);
        if (passwordError != null) {
            errors.add(passwordError);
        }
        if (displayName == null) {
            errors.add(new FieldErrorDto("displayName", "REQUIRED", "표시 이름을 입력해 주세요."));
        } else if (TextInput.countChars(displayName) < DISPLAY_NAME_MIN) {
            errors.add(new FieldErrorDto("displayName", "TOO_SHORT", "표시 이름은 2자 이상 입력해 주세요."));
        } else if (TextInput.countChars(displayName) > DISPLAY_NAME_MAX) {
            errors.add(new FieldErrorDto("displayName", "TOO_LONG", "표시 이름은 20자까지 입력할 수 있습니다."));
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        // 2. 이미 가입된 이메일 (F1-1)
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.EMAIL_TAKEN.name());
        }

        // 3. 저장. 비밀번호는 BCrypt 해시로만 저장합니다.
        //    동시에 같은 이메일로 가입하면 UNIQUE 제약(uk_users_email)이 막고, 같은 409로 응답합니다.
        LocalDateTime now = kstClock.now();
        User user;
        try {
            user = userRepository.saveAndFlush(new User(email, passwordEncoder.encode(password), displayName, now));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.EMAIL_TAKEN.name());
        }

        // 4. 인증 메일(F1-3)과 초대 기억(pending_invite)은 아직 만들지 않아서 둘 다 false입니다.
        //    verificationMailSent=false이면 화면은 A3에서 [다시 보내기]를 안내합니다(api-spec A-1).
        return new SignupResponse(user.getId(), user.getEmail(), user.getDisplayName(),
                user.isEmailVerified(), false, false);
    }

    // ----- A-2 로그인 -----

    /**
     * 실패 횟수와 잠금은 오류 응답을 보낼 때도 저장해야 하므로, 이 메서드가 던지는 오류로는 되돌리지 않습니다.
     * (검증 오류와 없는 이메일은 바꾼 값이 없어서 저장할 것도 없습니다.)
     */
    @Transactional(dontRollbackOn = ResponseStatusException.class)
    public LoginResult login(LoginRequest request) {
        // 1. 빈 값 검사
        String email = normalizeEmail(request.getEmail());
        String password = TextInput.trimToNull(request.getPassword());
        List<FieldErrorDto> errors = new ArrayList<>();
        if (email == null) {
            errors.add(new FieldErrorDto("email", "REQUIRED", "입력해 주세요."));
        }
        if (password == null) {
            errors.add(new FieldErrorDto("password", "REQUIRED", "입력해 주세요."));
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        // 2. 없는 이메일: 틀린 비밀번호와 같은 401 (어느 쪽이 틀렸는지 알리지 않음)
        User user = userRepository.findByEmail(email);
        if (user == null) {
            passwordMatches(password, getDummyPasswordHash());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS.name());
        }

        // 3. 잠겨 있으면 비밀번호를 확인하지 않고 429
        LocalDateTime now = kstClock.now();
        if (user.isLoginLocked(now)) {
            throw new RetryAfterException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.LOGIN_LOCKED,
                    kstClock.toOffset(user.getLockedUntil()));
        }

        // 4. 비밀번호가 틀림: 실패 1번. 5번째 실패로 잠기면 바로 429와 풀리는 시각을 줍니다.
        if (!passwordMatches(password, user.getPasswordHash())) {
            user.recordLoginFailure(now, MAX_LOGIN_FAILURES, LOCK_MINUTES);
            if (user.isLoginLocked(now)) {
                throw new RetryAfterException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.LOGIN_LOCKED,
                        kstClock.toOffset(user.getLockedUntil()));
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS.name());
        }

        // 5. 성공: 실패 횟수를 0으로 되돌리고 Access 토큰과 Refresh 토큰(쿠키, 14일)을 발급합니다.
        //    미인증 계정도 로그인할 수 있습니다(F1-2).
        user.recordLoginSuccess(now);
        AccessToken accessToken = accessTokenService.issue(user.getId());
        String refreshToken = refreshTokenService.issue(user.getId());
        LoginResponse response = new LoginResponse(accessToken.getValue(), accessToken.getExpiresAt(), toMe(user));
        return new LoginResult(response, refreshToken);
    }

    // ----- A-3 Access 토큰 재발급 -----

    /** 쿠키의 Refresh 토큰을 새 것으로 바꾸고 Access 토큰을 다시 발급합니다. 실패하면 401 REFRESH_INVALID */
    public RefreshResult refresh(String rawRefreshToken) {
        IssuedRefreshToken issued = refreshTokenService.rotate(rawRefreshToken);
        AccessToken accessToken = accessTokenService.issue(issued.getUserId());
        return new RefreshResult(new RefreshResponse(accessToken.getValue(), accessToken.getExpiresAt()),
                issued.getValue());
    }

    // ----- A-4 로그아웃 -----

    /** 그 기기의 Refresh 토큰을 무효로 합니다. 쿠키가 없어도 성공입니다. */
    public void logout(String rawRefreshToken) {
        refreshTokenService.revoke(rawRefreshToken);
    }

    // ----- A-5 내 정보 -----

    /** loginUserId는 Controller가 검증된 토큰의 sub에서 꺼낸 값입니다. 회원이 없으면 401입니다. */
    public MeResponse getMe(Long loginUserId) {
        User user = userRepository.findById(loginUserId).orElse(null);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED.name());
        }
        return toMe(user);
    }

    /**
     * Me 응답. 마지막에 본 팀이 삭제됐거나 내가 ACTIVE 팀원이 아니면 lastTeamId=null, lastTeamLost=true(F2).
     */
    private MeResponse toMe(User user) {
        Long lastTeamId = user.getLastTeamId();
        boolean lastTeamLost = false;
        if (lastTeamId != null) {
            Team team = teamRepository.findById(lastTeamId).orElse(null);
            TeamMember member = teamMemberRepository.findByTeamIdAndUserId(lastTeamId, user.getId());
            if (team == null || team.isDeleted() || member == null || !member.isActive()) {
                lastTeamId = null;
                lastTeamLost = true;
            }
        }
        return new MeResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.isEmailVerified(),
                lastTeamId, lastTeamLost, null, kstClock.nowWithOffset());
    }

    // ----- 입력 처리 -----

    /** 비밀번호 규칙 (api-spec 0-6: 8자 이상, 영문과 숫자를 각각 1자 이상, 100자까지). 맞으면 null */
    private FieldErrorDto checkPassword(String password) {
        if (password == null) {
            return new FieldErrorDto("password", "REQUIRED", "비밀번호를 입력해 주세요.");
        }
        int length = TextInput.countChars(password);
        if (length < PASSWORD_MIN) {
            return new FieldErrorDto("password", "TOO_SHORT", "비밀번호는 8자 이상 입력해 주세요.");
        }
        if (length > PASSWORD_MAX) {
            return new FieldErrorDto("password", "TOO_LONG", "비밀번호는 100자까지 입력할 수 있습니다.");
        }
        boolean hasLetter = HAS_LETTER.matcher(password).find();
        boolean hasDigit = HAS_DIGIT.matcher(password).find();
        if (!hasLetter && !hasDigit) {
            return new FieldErrorDto("password", "INVALID_FORMAT", "영문과 숫자를 각각 1자 이상 포함해 주세요.");
        }
        if (!hasLetter) {
            return new FieldErrorDto("password", "INVALID_FORMAT", "영문을 1자 이상 포함해 주세요.");
        }
        if (!hasDigit) {
            return new FieldErrorDto("password", "INVALID_FORMAT", "숫자를 1자 이상 포함해 주세요.");
        }
        // [확인 필요] BCrypt 한도: 한글 등을 섞어 72바이트를 넘으면 저장할 수 없어서 막습니다.
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            return new FieldErrorDto("password", "TOO_LONG", "비밀번호가 너무 깁니다. 영문 기준 72자까지 입력할 수 있습니다.");
        }
        return null;
    }

    /** BCrypt 비교. 72바이트를 넘는 비밀번호는 저장될 수 없으므로 틀린 것으로 봅니다. */
    private boolean passwordMatches(String rawPassword, String passwordHash) {
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            return false;
        }
        return passwordEncoder.matches(rawPassword, passwordHash);
    }

    private String getDummyPasswordHash() {
        if (dummyPasswordHash == null) {
            dummyPasswordHash = passwordEncoder.encode("timing-dummy-password-0");
        }
        return dummyPasswordHash;
    }

    /** 앞뒤 공백을 지우고 소문자로 바꿉니다(erd A1). 비어 있으면 null */
    private String normalizeEmail(String value) {
        String trimmed = TextInput.trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }
}
