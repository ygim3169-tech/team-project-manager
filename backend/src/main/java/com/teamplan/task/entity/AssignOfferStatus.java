package com.teamplan.task.entity;

/**
 * 배정 제안 상태 (erd C3 assign_offer.status)
 */
public enum AssignOfferStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    /** 24시간 미응답 (예약 작업 단계에서 사용) */
    EXPIRED,
    /** 업무 삭제·대상 탈퇴 */
    CANCELLED
}
