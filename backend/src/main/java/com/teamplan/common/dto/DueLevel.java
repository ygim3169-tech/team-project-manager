package com.teamplan.common.dto;

/**
 * 마감 단계 (api-spec 0-7 Due.dueLevel)
 * NONE: 마감일 없음·완료 / NORMAL: D-4 이상 / WARN: D-2·D-3 / DANGER: D-1·D-0 / OVERDUE: 지연
 */
public enum DueLevel {
    NONE,
    NORMAL,
    WARN,
    DANGER,
    OVERDUE
}
