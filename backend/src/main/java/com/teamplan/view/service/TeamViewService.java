package com.teamplan.view.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.teamplan.common.dto.UserRef;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.task.service.TaskService;
import com.teamplan.team.entity.Team;
import com.teamplan.team.entity.TeamMember;
import com.teamplan.team.repository.TeamMemberRepository;
import com.teamplan.view.dto.LeaderKickInfo;
import com.teamplan.view.dto.MemberCan;
import com.teamplan.view.dto.TeamCan;
import com.teamplan.view.dto.TeamInfo;
import com.teamplan.view.dto.TeamMe;
import com.teamplan.view.dto.TeamMemberRow;
import com.teamplan.view.dto.TeamViewResponse;

import lombok.RequiredArgsConstructor;

/**
 * 팀 화면 조회 (api-spec D-6, ui-spec C8).
 * 팀 삭제·내보내기 요청과 투표(L9), 팀장 내보내기·교체(L10)는 아직 없어서
 * kickVote, myKickRequest, deleteRequest, election은 null이고 팀장 내보내기 요청 수는 0입니다.
 */
@Service
@RequiredArgsConstructor
public class TeamViewService {

    private static final String LEADER = "LEADER";
    private static final String MEMBER = "MEMBER";

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TeamMemberRepository teamMemberRepository;

    public TeamViewResponse getTeam(Long teamId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        boolean leader = team.isLeader(loginUserId);
        List<Task> tasks = taskRepository.findByTeamIdAndDeletedAtIsNullOrderByIdAsc(teamId);

        // ACTIVE 팀원: 팀장 먼저, 그다음 참여 순
        List<TeamMember> activeMembers = new ArrayList<>();
        for (TeamMember member : teamMemberRepository.findByTeamIdOrderByIdAsc(teamId)) {
            if (member.isActive()) {
                activeMembers.add(member);
            }
        }
        activeMembers.sort((a, b) -> {
            boolean aLeader = team.isLeader(a.getUserId());
            boolean bLeader = team.isLeader(b.getUserId());
            if (aLeader != bLeader) {
                return aLeader ? -1 : 1;
            }
            return a.getJoinedAt().compareTo(b.getJoinedAt());
        });

        List<TeamMemberRow> members = new ArrayList<>();
        for (TeamMember member : activeMembers) {
            Long userId = member.getUserId();
            boolean rowLeader = team.isLeader(userId);
            String role = rowLeader ? LEADER : MEMBER;
            // [내보내기 요청]: 본인·팀장이 아닐 때. 진행 중인 요청·투표 확인은 팀 운영 단계(L9)에서 더합니다.
            boolean kickRequest = !userId.equals(loginUserId) && !rowLeader;
            members.add(new TeamMemberRow(taskService.toUserRef(teamId, userId), role,
                    kstClock.toOffset(member.getJoinedAt()), countOpenTasks(tasks, userId),
                    null, null, new MemberCan(kickRequest), null));
        }

        UserRef leaderRef = null;
        if (team.getLeaderUserId() != null) {
            leaderRef = taskService.toUserRef(teamId, team.getLeaderUserId());
        }

        // 팀장 내보내기 현황은 팀장 외 팀원에게만 줍니다(Q10). 과반 기준 = floor(팀장을 뺀 팀원 수 ÷ 2) + 1
        LeaderKickInfo leaderKick = null;
        if (!leader) {
            int nonLeaderCount = activeMembers.size();
            if (team.getLeaderUserId() != null) {
                nonLeaderCount = nonLeaderCount - 1;
            }
            leaderKick = new LeaderKickInfo(false, 0, nonLeaderCount / 2 + 1, null, team.getLeaderUserId() != null);
        }

        TeamInfo teamInfo = new TeamInfo(team.getId(), team.getName(), activeMembers.size(), team.getCapacity(), tasks.size());
        TeamMe me = new TeamMe(loginUserId, leader ? LEADER : MEMBER);
        TeamCan can = new TeamCan(leader, true, !leader);
        String leaveBlockedReason = null;
        if (leader) {
            leaveBlockedReason = "LEADER_CANNOT_LEAVE";
        }
        boolean soleMember = activeMembers.size() == 1;

        return new TeamViewResponse(teamInfo, me, leaderRef, members, null, leaderKick, null, can,
                soleMember, leaveBlockedReason, kstClock.nowWithOffset());
    }

    /** 완료하지 않은 담당 건수 (내보내기 미리 보기 "업무 N건") */
    private int countOpenTasks(List<Task> tasks, Long userId) {
        int count = 0;
        for (Task task : tasks) {
            for (TaskAssignment assignment : taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(task.getId())) {
                if (assignment.getUserId().equals(userId) && assignment.getStatus() != TaskStatus.DONE) {
                    count++;
                }
            }
        }
        return count;
    }
}
