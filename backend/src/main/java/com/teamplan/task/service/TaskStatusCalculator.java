package com.teamplan.task.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.task.repository.TaskAssignmentRepository;

import lombok.RequiredArgsConstructor;

/**
 * 업무 전체 상태 계산 (features F8, erd 0-1). 담당 배정이 바뀌는 모든 처리가 이 클래스만 부릅니다.
 * 담당 0명 → 할 일 + 담당자 없는 업무 / 전원 할 일 → 할 일 / 전원 완료 → 완료 / 그 밖 → 진행 중
 */
@Service
@RequiredArgsConstructor
public class TaskStatusCalculator {

    private final TaskAssignmentRepository taskAssignmentRepository;

    public void recalculate(Task task, LocalDateTime now) {
        List<TaskAssignment> assignments = taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(task.getId());
        if (assignments.isEmpty()) {
            task.applyAssignmentState(TaskStatus.TODO, true, now);
            return;
        }
        boolean allTodo = true;
        boolean allDone = true;
        for (TaskAssignment assignment : assignments) {
            if (assignment.getStatus() != TaskStatus.TODO) {
                allTodo = false;
            }
            if (assignment.getStatus() != TaskStatus.DONE) {
                allDone = false;
            }
        }
        TaskStatus status = TaskStatus.IN_PROGRESS;
        if (allTodo) {
            status = TaskStatus.TODO;
        } else if (allDone) {
            status = TaskStatus.DONE;
        }
        task.applyAssignmentState(status, false, now);
    }
}
