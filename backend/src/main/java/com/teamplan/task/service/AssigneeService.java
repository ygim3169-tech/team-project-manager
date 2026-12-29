package com.teamplan.task.service;

import jakarta.transaction.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.activity.entity.ActivityCategory;
import com.teamplan.activity.entity.ActivityEventType;
import com.teamplan.activity.entity.ActivityLog;
import com.teamplan.activity.repository.ActivityLogRepository;
import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.AssigneeRef;
import com.teamplan.task.dto.AssignmentStateResponse;
import com.teamplan.task.dto.StatusChangeRequest;
import com.teamplan.task.dto.StatusChangeResponse;
import com.teamplan.task.entity.AssignmentEndReason;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.team.entity.Team;

import lombok.RequiredArgsConstructor;

/**
 * 담당자 빼기(F6-4, api-spec E-5)와 담당자별 상태 변경(F8, api-spec F-7).
 */
@Service
@RequiredArgsConstructor
public class AssigneeService {

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskLookupService taskLookupService;
    private final TaskStatusCalculator taskStatusCalculator;
    private final ActivityLogRepository activityLogRepository;

    /** E-5 담당자 빼기 → 200. 팀장만. 0명이 되면 담당자 없는 업무로 돌아갑니다. 활동 기록은 남기지 않습니다 */
    @Transactional
    public synchronized AssignmentStateResponse removeAssignee(Long teamId, Long taskId, Long targetUserId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        if (!team.isLeader(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
        taskLookupService.requireNotDeleted(task);
        TaskAssignment assignment = taskLookupService.findActiveAssignment(taskId, targetUserId);
        if (assignment == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }

        LocalDateTime now = kstClock.now();
        assignment.end(AssignmentEndReason.REMOVED, now);
        taskStatusCalculator.recalculate(task, now);
        return new AssignmentStateResponse(task.getStatus(), task.isUnassigned());
    }

    /** F-7 담당자별 상태 변경 → 200. 본인 담당 건, 또는 팀장이 대신 변경 */
    @Transactional
    public synchronized StatusChangeResponse changeStatus(Long teamId, Long taskId, Long targetUserId,
                                                          Long loginUserId, StatusChangeRequest body) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        boolean leader = team.isLeader(loginUserId);
        if (!targetUserId.equals(loginUserId) && !leader) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
        if (body == null || body.getStatus() == null) {
            throw new ValidationFailedException("status", "REQUIRED", "상태를 골라 주세요.");
        }
        taskLookupService.requireNotDeleted(task);
        TaskAssignment assignment = taskLookupService.findActiveAssignment(taskId, targetUserId);
        if (assignment == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }

        TaskStatus from = assignment.getStatus();
        TaskStatus to = body.getStatus();
        // 같은 값이면 아무것도 바꾸지 않고 기록도 남기지 않습니다.
        if (from != to) {
            LocalDateTime now = kstClock.now();
            assignment.changeStatus(to, now);
            taskStatusCalculator.recalculate(task, now);

            Map<String, String> detail = new HashMap<>();
            detail.put("from", from.name());
            detail.put("to", to.name());
            Long onBehalfOf = null;
            if (!targetUserId.equals(loginUserId)) {
                onBehalfOf = targetUserId;
            }
            activityLogRepository.save(new ActivityLog(teamId, ActivityCategory.TASK, ActivityEventType.STATUS_CHANGED,
                    loginUserId, onBehalfOf, task.getId(), task.getTitle(), detail, now));
        }

        UserRef user = taskService.toUserRef(teamId, targetUserId);
        AssigneeRef assignee = new AssigneeRef(user, assignment.getStatus(), assignment.isAutoAssigned());
        return new StatusChangeResponse(assignee, task.getStatus());
    }
}
