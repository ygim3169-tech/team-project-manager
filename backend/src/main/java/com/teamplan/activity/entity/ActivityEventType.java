package com.teamplan.activity.entity;

/**
 * 활동 기록 사건 (erd E1 activity_log.event_type).
 * 지금 단계에서 쓰는 업무 등록만 둡니다. 다른 사건은 해당 기능을 만들 때 추가합니다.
 */
public enum ActivityEventType {
    TASK_CREATED,
    /** 담당자별 상태 변경 (F8, F12) */
    STATUS_CHANGED
}
