package com.teamplan.task.entity;

/**
 * 업무 전체 상태와 담당자별 상태 (erd C1 task.status, C2 task_assignment.status)
 */
public enum TaskStatus {
    TODO,
    IN_PROGRESS,
    DONE
}
