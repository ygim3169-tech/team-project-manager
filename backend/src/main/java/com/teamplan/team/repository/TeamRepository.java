package com.teamplan.team.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.team.entity.Team;

/**
 * 팀 (erd B1 team). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface TeamRepository extends JpaRepository<Team, Long> {
}
