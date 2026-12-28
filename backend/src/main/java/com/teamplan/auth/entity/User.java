package com.teamplan.auth.entity;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 (erd A1 users). DB 연동 전이라 일반 클래스입니다.
 * 로그인 단계 전이라 비밀번호·로그인 잠금 열은 아직 두지 않습니다.
 */
@Getter
@NoArgsConstructor
public class User {

    private Long id;
    private String email;
    private String displayName;
    private LocalDateTime emailVerifiedAt;
    private LocalDateTime createdAt;

    public User(String email, String displayName, LocalDateTime emailVerifiedAt, LocalDateTime createdAt) {
        this.email = email;
        this.displayName = displayName;
        this.emailVerifiedAt = emailVerifiedAt;
        this.createdAt = createdAt;
    }

    /** 저장소가 저장할 때 새 ID를 붙입니다. 다른 곳에서는 부르지 않습니다. */
    public void assignId(Long id) {
        this.id = id;
    }
}
