package com.teamplan.task.entity;

/**
 * 담당 요청 상태 (erd C4 assign_request.status)
 */
public enum AssignRequestStatus {
    PENDING,
    APPROVED,
    REJECTED,
    /** 요청자 취소·업무 삭제·요청자 탈퇴 */
    CANCELLED,
    /** 12시간이 지나 팀원 투표로 넘어감 (투표 단계에서 사용) */
    ESCALATED
}
