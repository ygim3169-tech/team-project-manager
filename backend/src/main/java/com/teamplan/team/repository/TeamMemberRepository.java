package com.teamplan.team.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.teamplan.team.entity.TeamMember;

/**
 * 팀 참여 임시 저장소 (ArrayList)
 */
@Repository
public class TeamMemberRepository {

    private final List<TeamMember> members = new ArrayList<>();
    private long nextId = 1;

    /** 새 ID를 붙여 저장하고, 저장한 객체를 돌려줍니다. */
    public synchronized TeamMember save(TeamMember member) {
        member.assignId(nextId);
        nextId++;
        members.add(member);
        return member;
    }

    /** 그 팀에서 그 사람의 참여 행을 찾습니다. 나간 사람도 돌려줍니다. 참여한 적이 없으면 null입니다. */
    public synchronized TeamMember findByTeamIdAndUserId(Long teamId, Long userId) {
        for (TeamMember member : members) {
            if (member.getTeamId().equals(teamId) && member.getUserId().equals(userId)) {
                return member;
            }
        }
        return null;
    }

    /** 그 팀의 참여 행 전체(나간 사람 포함)를 참여한 순서대로 돌려줍니다. */
    public synchronized List<TeamMember> findByTeamId(Long teamId) {
        List<TeamMember> result = new ArrayList<>();
        for (TeamMember member : members) {
            if (member.getTeamId().equals(teamId)) {
                result.add(member);
            }
        }
        return result;
    }
}
