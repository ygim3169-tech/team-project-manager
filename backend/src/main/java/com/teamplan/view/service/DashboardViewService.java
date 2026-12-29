package com.teamplan.view.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.teamplan.common.dto.Due;
import com.teamplan.common.dto.DueLevel;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.TaskRow;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.task.service.TaskService;
import com.teamplan.team.entity.TeamMember;
import com.teamplan.team.repository.TeamMemberRepository;
import com.teamplan.view.dto.DashboardResponse;
import com.teamplan.view.dto.DashboardSummary;
import com.teamplan.view.dto.MemberProgress;

import lombok.RequiredArgsConstructor;

/**
 * 대시보드 조회 (features F11, api-spec D-3).
 * 진행률 = 완료 ÷ 담당자가 있는 업무(임시 목록 제외). 마감일 없는 업무는 임박·지연에서 뺍니다.
 * member를 고르면 요약·팀원별 현황·임박·지연이 모두 그 사람이 담당한 업무 기준입니다.
 */
@Service
@RequiredArgsConstructor
public class DashboardViewService {

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TeamMemberRepository teamMemberRepository;

    public DashboardResponse getDashboard(Long teamId, Long loginUserId, Long member) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        UserRef filterMember = null;
        if (member != null) {
            if (!teamPermission.isActiveMember(teamId, member)) {
                throw new ValidationFailedException("member", "NOT_A_TEAM_MEMBER", "이 팀의 팀원이 아닙니다.");
            }
            filterMember = taskService.toUserRef(teamId, member);
        }

        // 대상 업무: 삭제되지 않은 업무. 한 명을 고르면 그 사람이 담당 중인 업무만
        List<Task> tasks = new ArrayList<>();
        for (Task task : taskRepository.findByTeamIdAndDeletedAtIsNullOrderByIdAsc(teamId)) {
            if (member == null || isAssignee(task.getId(), member)) {
                tasks.add(task);
            }
        }

        int tracked = 0;
        int done = 0;
        int inProgress = 0;
        List<Task> dueSoonTasks = new ArrayList<>();
        List<Task> overdueTasks = new ArrayList<>();
        boolean hasDanger = false;
        for (Task task : tasks) {
            if (!task.isUnassigned()) {
                tracked++;
                if (task.getStatus() == TaskStatus.DONE) {
                    done++;
                }
                if (task.getStatus() == TaskStatus.IN_PROGRESS) {
                    inProgress++;
                }
            }
            // KstClock이 완료 업무와 마감일 없는 업무는 NONE으로 줍니다.
            Due due = kstClock.toDue(task.getDueDate(), task.getStatus());
            if (due.getDueLevel() == DueLevel.WARN || due.getDueLevel() == DueLevel.DANGER) {
                dueSoonTasks.add(task);
                if (due.getDueLevel() == DueLevel.DANGER) {
                    hasDanger = true;
                }
            } else if (due.getDueLevel() == DueLevel.OVERDUE) {
                overdueTasks.add(task);
            }
        }
        Integer progressRate = null;
        if (tracked > 0) {
            progressRate = done * 100 / tracked;
        }
        DueLevel dueSoonLevel = DueLevel.NONE;
        if (hasDanger) {
            dueSoonLevel = DueLevel.DANGER;
        } else if (!dueSoonTasks.isEmpty()) {
            dueSoonLevel = DueLevel.WARN;
        }
        DashboardSummary summary = new DashboardSummary(tracked, done, progressRate, inProgress,
                dueSoonTasks.size(), dueSoonLevel, overdueTasks.size());

        // 마감일 순(임박), 오래된 순(지연). 같으면 등록 순
        dueSoonTasks.sort(this::compareByDueDate);
        overdueTasks.sort(this::compareByDueDate);

        return new DashboardResponse(filterMember, summary, buildMembers(teamId, member),
                toRows(dueSoonTasks), toRows(overdueTasks), kstClock.nowWithOffset());
    }

    /** 팀원별 현황: ACTIVE 팀원 이름순. 담당자별 상태로 셉니다(F11) */
    private List<MemberProgress> buildMembers(Long teamId, Long member) {
        List<Task> teamTasks = taskRepository.findByTeamIdAndDeletedAtIsNullOrderByIdAsc(teamId);
        List<MemberProgress> members = new ArrayList<>();
        for (TeamMember teamMember : teamMemberRepository.findByTeamIdOrderByIdAsc(teamId)) {
            if (!teamMember.isActive()) {
                continue;
            }
            if (member != null && !teamMember.getUserId().equals(member)) {
                continue;
            }
            int assigned = 0;
            int inProgress = 0;
            int done = 0;
            for (Task task : teamTasks) {
                for (TaskAssignment assignment : taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(task.getId())) {
                    if (assignment.getUserId().equals(teamMember.getUserId())) {
                        assigned++;
                        if (assignment.getStatus() == TaskStatus.IN_PROGRESS) {
                            inProgress++;
                        } else if (assignment.getStatus() == TaskStatus.DONE) {
                            done++;
                        }
                    }
                }
            }
            members.add(new MemberProgress(taskService.toUserRef(teamId, teamMember.getUserId()),
                    assigned, inProgress, done));
        }
        members.sort((a, b) -> a.getUser().getDisplayName().compareTo(b.getUser().getDisplayName()));
        return members;
    }

    private boolean isAssignee(Long taskId, Long userId) {
        for (TaskAssignment assignment : taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(taskId)) {
            if (assignment.getUserId().equals(userId)) {
                return true;
            }
        }
        return false;
    }

    private int compareByDueDate(Task a, Task b) {
        int byDue = a.getDueDate().compareTo(b.getDueDate());
        if (byDue != 0) {
            return byDue;
        }
        return a.getCreatedAt().compareTo(b.getCreatedAt());
    }

    private List<TaskRow> toRows(List<Task> tasks) {
        List<TaskRow> rows = new ArrayList<>();
        for (Task task : tasks) {
            rows.add(taskService.toTaskRow(task));
        }
        return rows;
    }
}
