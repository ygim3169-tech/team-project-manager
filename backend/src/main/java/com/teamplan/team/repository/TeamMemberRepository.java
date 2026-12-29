package com.teamplan.team.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.team.entity.TeamMember;

/**
 * 팀 참여 (erd B3 team_member). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {

    /** 팀·사람당 한 행이라 없으면 null입니다. */
    TeamMember findByTeamIdAndUserId(Long teamId, Long userId);

    /** 팀의 참여 행 전체 (탈퇴 포함), 참여 순 */
    List<TeamMember> findByTeamIdOrderByIdAsc(Long teamId);
}
