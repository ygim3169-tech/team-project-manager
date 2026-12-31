package com.teamplan.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 (erd A1 users).
 * passwordHash는 BCrypt 해시입니다. 응답 DTO에 넣거나 로그로 남기지 않습니다.
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String email;
    private String passwordHash;
    private String displayName;
    private LocalDateTime emailVerifiedAt;
    private int failedLoginCount;
    private LocalDateTime lockedUntil;
    private Long lastTeamId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 가입(api-spec A-1). 이메일 인증 전이고, 팀·권한 정보는 없습니다. */
    public User(String email, String passwordHash, String displayName, LocalDateTime createdAt) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.emailVerifiedAt = null;
        this.failedLoginCount = 0;
        this.lockedUntil = null;
        this.lastTeamId = null;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    /** 지금 로그인이 잠겨 있는지 (F1-2: 5번 연속 실패하면 10분) */
    public boolean isLoginLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /**
     * 로그인 실패를 1번 셉니다. maxFailures번이 되면 lockMinutes분 동안 잠그고 횟수를 0으로 되돌립니다(api-spec A-2).
     * 지난 잠금이 남아 있으면 먼저 지웁니다.
     */
    public void recordLoginFailure(LocalDateTime now, int maxFailures, int lockMinutes) {
        if (lockedUntil != null && !now.isBefore(lockedUntil)) {
            this.lockedUntil = null;
        }
        this.failedLoginCount = failedLoginCount + 1;
        if (failedLoginCount >= maxFailures) {
            this.lockedUntil = now.plusMinutes(lockMinutes);
            this.failedLoginCount = 0;
        }
        this.updatedAt = now;
    }

    /** 마지막에 본 팀을 바꿉니다(api-spec B-2). */
    public void changeLastTeam(Long teamId, LocalDateTime now) {
        this.lastTeamId = teamId;
        this.updatedAt = now;
    }

    /** 로그인 성공: 실패 횟수와 지난 잠금을 지웁니다. */
    public void recordLoginSuccess(LocalDateTime now) {
        if (failedLoginCount != 0 || lockedUntil != null) {
            this.failedLoginCount = 0;
            this.lockedUntil = null;
            this.updatedAt = now;
        }
    }
}
