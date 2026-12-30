package com.teamplan.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.auth.entity.User;

/**
 * 회원 (erd A1 users). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /** 이메일은 소문자로 저장하므로 소문자로 바꾼 값으로 찾습니다. 없으면 null입니다. */
    User findByEmail(String email);

    boolean existsByEmail(String email);
}
