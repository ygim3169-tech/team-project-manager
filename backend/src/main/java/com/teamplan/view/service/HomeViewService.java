package com.teamplan.view.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.TaskRow;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.task.service.TaskService;
import com.teamplan.team.entity.Team;
import com.teamplan.view.dto.HomeResponse;
import com.teamplan.view.dto.MyTaskCan;
import com.teamplan.view.dto.MyTaskRow;
import com.teamplan.view.dto.OfferRow;
import com.teamplan.view.dto.OthersGroup;
import com.teamplan.view.dto.UnassignedCan;
import com.teamplan.view.dto.UnassignedRow;

import lombok.RequiredArgsConstructor;

/**
 * 홈 화면 조회 (api-spec D-2, features F9·F10, ui-spec C1)
 */
@Service
@RequiredArgsConstructor
public class HomeViewService {

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    /**
     * @param others ④ 다른 사람 업무 필터로 고른 userId 목록. 비어 있으면 전체
     */
    public HomeResponse getHome(Long teamId, Long loginUserId, List<Long> others) {
        // 1. 팀원 확인 (api-spec 0-3)
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        boolean leader = team.isLeader(loginUserId);

        // 2. 필터 검증: 고른 사람은 모두 이 팀의 ACTIVE 팀원이어야 합니다. 중복은 하나로 합칩니다.
        List<Long> filterUserIds = new ArrayList<>();
        if (others != null) {
            for (Long userId : others) {
                if (userId != null && !filterUserIds.contains(userId)) {
                    filterUserIds.add(userId);
                }
            }
        }
        List<UserRef> filterUsers = new ArrayList<>();
        for (Long userId : filterUserIds) {
            if (!teamPermission.isActiveMember(teamId, userId)) {
                throw new ValidationFailedException("others", "NOT_A_TEAM_MEMBER", "이 팀의 팀원이 아닌 사람이 있습니다.");
            }
            filterUsers.add(taskService.toUserRef(teamId, userId));
        }
        boolean filtered = !filterUserIds.isEmpty();

        // 3. 삭제되지 않은 업무를 홈 순서로 정렬 (F9)
        List<Task> tasks = taskRepository.findByTeamIdAndDeletedAtIsNull(teamId);
        tasks.sort(this::compareForHome);

        // 4. 그룹 나누기: 내가 담당 중 → ② / 담당자 없음 → ③ / 나머지 → ④
        List<MyTaskRow> mine = new ArrayList<>();
        List<UnassignedRow> unassigned = new ArrayList<>();
        List<TaskRow> otherItems = new ArrayList<>();
        for (Task task : tasks) {
            List<TaskAssignment> assignments = taskAssignmentRepository.findActiveByTaskId(task.getId());
            TaskAssignment myAssignment = findAssignmentOf(assignments, loginUserId);
            TaskRow row = taskService.toTaskRow(task);

            if (myAssignment != null) {
                boolean auto = myAssignment.isAutoAssigned();
                mine.add(new MyTaskRow(row, myAssignment.getStatus(), auto, new MyTaskCan(auto)));
            } else if (task.isUnassigned()) {
                // 담당 요청 기능 전이라 내 요청(myRequest)은 없고, [요청 취소]도 없습니다.
                UnassignedCan can = new UnassignedCan(!leader, false, leader);
                unassigned.add(new UnassignedRow(row, null, can));
            } else if (!filtered || hasAnyAssignee(assignments, filterUserIds)) {
                otherItems.add(row);
            }
        }

        // ① 받은 배정 제안은 배정 제안 기능 전이라 빈 목록입니다.
        List<OfferRow> offers = new ArrayList<>();
        OthersGroup othersGroup = new OthersGroup(otherItems.size(), filtered, filterUsers, otherItems);
        return new HomeResponse(tasks.isEmpty(), offers, mine, unassigned, othersGroup, kstClock.nowWithOffset());
    }

    private TaskAssignment findAssignmentOf(List<TaskAssignment> assignments, Long userId) {
        for (TaskAssignment assignment : assignments) {
            if (assignment.getUserId().equals(userId)) {
                return assignment;
            }
        }
        return null;
    }

    /** 공동 담당이면 고른 사람이 담당자 중 한 명이기만 하면 포함합니다(F10). */
    private boolean hasAnyAssignee(List<TaskAssignment> assignments, List<Long> userIds) {
        for (TaskAssignment assignment : assignments) {
            if (userIds.contains(assignment.getUserId())) {
                return true;
            }
        }
        return false;
    }

    /** 마감일이 가까운 순, 마감일 없는 업무는 뒤, 같으면 등록한 순, 그다음 ID 순 */
    private int compareForHome(Task a, Task b) {
        if (a.getDueDate() == null && b.getDueDate() != null) {
            return 1;
        }
        if (a.getDueDate() != null && b.getDueDate() == null) {
            return -1;
        }
        if (a.getDueDate() != null) {
            int byDue = a.getDueDate().compareTo(b.getDueDate());
            if (byDue != 0) {
                return byDue;
            }
        }
        int byCreated = a.getCreatedAt().compareTo(b.getCreatedAt());
        if (byCreated != 0) {
            return byCreated;
        }
        return a.getId().compareTo(b.getId());
    }
}
