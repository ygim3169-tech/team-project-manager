package com.teamplan.auth.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.teamplan.auth.entity.User;

/**
 * 회원 임시 저장소. DB 연동 전이라 ArrayList에 저장하고, 서버를 다시 시작하면 가상 데이터로 돌아갑니다.
 */
@Repository
public class UserRepository {

    private final List<User> users = new ArrayList<>();
    private long nextId = 1;

    /** 새 ID를 붙여 저장하고, 저장한 객체를 돌려줍니다. */
    public synchronized User save(User user) {
        user.assignId(nextId);
        nextId++;
        users.add(user);
        return user;
    }

    /** ID로 찾습니다. 없으면 null을 돌려주므로, 부르는 쪽에서 오류로 처리합니다. */
    public synchronized User findById(Long id) {
        for (User user : users) {
            if (user.getId().equals(id)) {
                return user;
            }
        }
        return null;
    }
}
