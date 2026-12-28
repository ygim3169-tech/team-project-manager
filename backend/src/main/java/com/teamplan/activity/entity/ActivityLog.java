package com.teamplan.activity.entity;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 활동 기록 (erd E1 activity_log). 추가만 하고 고치거나 지우지 않습니다.
 * 지금 단계에 필요한 열만 둡니다(대상자·투표·상세 내용은 해당 기능 단계에서 추가).
 */
@Getter
@NoArgsConstructor
public class ActivityLog {

    private Long id;
    private Long teamId;
    private ActivityCategory category;
    private ActivityEventType eventType;
    private Long actorUserId;
    private Long taskId;
    private String taskTitle;
    private LocalDateTime createdAt;

    /**
     * @param taskTitle 기록하는 순간의 업무 제목 사본
     */
    public ActivityLog(Long teamId, ActivityCategory category, ActivityEventType eventType,
                       Long actorUserId, Long taskId, String taskTitle, LocalDateTime createdAt) {
        this.teamId = teamId;
        this.category = category;
        this.eventType = eventType;
        this.actorUserId = actorUserId;
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.createdAt = createdAt;
    }

    /** 저장소가 저장할 때 새 ID를 붙입니다. 다른 곳에서는 부르지 않습니다. */
    public void assignId(Long id) {
        this.id = id;
    }
}
