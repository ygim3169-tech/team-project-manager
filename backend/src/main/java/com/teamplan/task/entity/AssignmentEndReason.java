package com.teamplan.task.entity;

/**
 * 담당을 끝낸 이유 (erd C2 task_assignment.end_reason)
 */
public enum AssignmentEndReason {
    /** 팀장이 뺌 (F6-4) */
    REMOVED,
    /** 자동 배정 거부 (F15-3) */
    REFUSED,
    /** 탈퇴·내보내기·퇴출 */
    MEMBER_LEFT
}
