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
 * 회원 (erd A1 users). 로그인 단계 전이라 비밀번호·로그인 잠금 열은 아직 두지 않습니다.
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
    private String displayName;
    private LocalDateTime emailVerifiedAt;
    private LocalDateTime createdAt;

    public User(String email, String displayName, LocalDateTime emailVerifiedAt, LocalDateTime createdAt) {
        this.email = email;
        this.displayName = displayName;
        this.emailVerifiedAt = emailVerifiedAt;
        this.createdAt = createdAt;
    }
}
