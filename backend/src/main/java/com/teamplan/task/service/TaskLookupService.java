package com.teamplan.task.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.common.dto.ErrorCode;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

/**
 * 업무와 담당 배정을 찾는 공통 처리. 업무·담당 기능의 Service가 함께 씁니다.
 */
@Service
@RequiredArgsConstructor
public class TaskLookupService {

    /** 진행 중인 담당 배정은 업무·사람마다 1개 (02_create_tables.sql). 배정을 저장하는 Service가 409 변환에 씁니다 */
    public static final String UK_ASSIGNMENT_ACTIVE = "uk_task_assignment_active";

    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    /** 그 팀의 업무를 찾습니다. 삭제된 업무도 돌려줍니다. 없거나 다른 팀 업무면 404 NOT_FOUND */
    public Task getTaskInTeam(Long teamId, Long taskId) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null || !task.getTeamId().equals(teamId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }
        return task;
    }

    /** 삭제된 업무면 409 TASK_DELETED */
    public void requireNotDeleted(Task task) {
        if (task.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.TASK_DELETED.name());
        }
    }

    /** 그 사람의 진행 중인 담당 배정. 담당자가 아니면 null */
    public TaskAssignment findActiveAssignment(Long taskId, Long userId) {
        List<TaskAssignment> assignments = taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(taskId);
        for (TaskAssignment assignment : assignments) {
            if (assignment.getUserId().equals(userId)) {
                return assignment;
            }
        }
        return null;
    }
}
