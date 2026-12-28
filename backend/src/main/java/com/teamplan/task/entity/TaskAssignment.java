package com.teamplan.task.entity;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 담당 배정과 담당자별 상태 (erd C2 task_assignment).
 * endedAt이 null이면 지금 담당 중입니다.
 */
@Getter
@NoArgsConstructor
public class TaskAssignment {

    private Long id;
    private Long taskId;
    private Long userId;
    private TaskStatus status;
    private AssignmentSource source;
    private LocalDateTime assignedAt;
    private LocalDateTime statusChangedAt;
    private LocalDateTime endedAt;

    /** 담당을 맡습니다. 처음 상태는 할 일(TODO)입니다. */
    public TaskAssignment(Long taskId, Long userId, AssignmentSource source, LocalDateTime assignedAt) {
        this.taskId = taskId;
        this.userId = userId;
        this.status = TaskStatus.TODO;
        this.source = source;
        this.assignedAt = assignedAt;
    }

    /** 저장소가 저장할 때 새 ID를 붙입니다. 다른 곳에서는 부르지 않습니다. */
    public void assignId(Long id) {
        this.id = id;
    }

    /** 담당자별 상태를 바꿉니다(F8). */
    public void changeStatus(TaskStatus status, LocalDateTime changedAt) {
        this.status = status;
        this.statusChangedAt = changedAt;
    }

    public boolean isActive() {
        return endedAt == null;
    }

    public boolean isAutoAssigned() {
        return source == AssignmentSource.AUTO;
    }
}
