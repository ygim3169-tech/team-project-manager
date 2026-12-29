package com.teamplan.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.auth.entity.User;

/**
 * 회원 (erd A1 users). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface UserRepository extends JpaRepository<User, Long> {
}
