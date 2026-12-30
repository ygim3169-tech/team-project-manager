package com.teamplan.auth.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.teamplan.auth.entity.RefreshToken;

/**
 * Refresh 토큰 (erd A2 refresh_token). save는 JpaRepository의 것을 씁니다.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** 해시는 UNIQUE라 없으면 null입니다. */
    RefreshToken findByTokenHash(String tokenHash);

    /** 그 사람의 아직 무효가 아닌 토큰 (탈취 의심 시 모두 무효로 함) */
    List<RefreshToken> findByUserIdAndRevokedAtIsNull(Long userId);
}
