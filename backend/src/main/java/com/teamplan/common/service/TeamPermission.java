package com.teamplan.common.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.auth.entity.User;
import com.teamplan.auth.repository.UserRepository;
import com.teamplan.common.dto.ErrorCode;
import com.teamplan.team.entity.Team;
import com.teamplan.team.entity.TeamMember;
import com.teamplan.team.repository.TeamMemberRepository;
import com.teamplan.team.repository.TeamRepository;

import lombok.RequiredArgsConstructor;

/**
 * 팀 API의 공통 검사(api-spec 0-3)를 순서대로 합니다.
 * 이메일 인증 검사(②)는 로그인 단계에서 붙입니다.
 */
@Service
@RequiredArgsConstructor
public class TeamPermission {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;

    /**
     * 지금 사용자가 그 팀의 ACTIVE 팀원인지 확인하고, 그 팀원의 참여 행을 돌려줍니다.
     * ① 사용자가 없으면 401 UNAUTHENTICATED
     * ③ 팀이 없거나 참여한 적이 없으면 404 NOT_FOUND
     * ④ 팀이 삭제됐거나 지금 ACTIVE 팀원이 아니면 410 NOT_A_MEMBER (사유는 알리지 않음)
     */
    public TeamMember requireActiveMember(Long teamId, Long loginUserId) {
        User user = userRepository.findById(loginUserId).orElse(null);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED.name());
        }

        Team team = teamRepository.findById(teamId).orElse(null);
        TeamMember member = teamMemberRepository.findByTeamIdAndUserId(teamId, loginUserId);
        if (team == null || member == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }

        if (team.isDeleted() || !member.isActive()) {
            throw new ResponseStatusException(HttpStatus.GONE, ErrorCode.NOT_A_MEMBER.name());
        }
        return member;
    }

    /**
     * requireActiveMember를 통과한 뒤 팀 정보가 필요할 때 씁니다.
     * 통과한 뒤라 팀이 반드시 있습니다.
     */
    public Team getTeam(Long teamId) {
        Team team = teamRepository.findById(teamId).orElse(null);
        if (team == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }
        return team;
    }

    /** 그 사람이 지금 그 팀의 ACTIVE 팀원인지 (팀원 ID 목록 검증에 씀, api-spec 0-6) */
    public boolean isActiveMember(Long teamId, Long userId) {
        TeamMember member = teamMemberRepository.findByTeamIdAndUserId(teamId, userId);
        return member != null && member.isActive();
    }
}
