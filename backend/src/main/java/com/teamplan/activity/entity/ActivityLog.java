package com.teamplan.activity.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 활동 기록 (erd E1 activity_log). 추가만 하고 고치거나 지우지 않습니다.
 * 지금 단계에 필요한 열만 둡니다(대상자·투표·상세 내용은 해당 기능 단계에서 추가).
 */
@Entity
@Table(name = "activity_log")
@Getter
@NoArgsConstructor
public class ActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long teamId;
    @Enumerated(EnumType.STRING)
    private ActivityCategory category;
    @Enumerated(EnumType.STRING)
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

    /** 팀장이 대신 바꿨을 때 원래 담당자 (erd E1 on_behalf_of_user_id). 없으면 null */
    private Long onBehalfOfUserId;

    /** 사건별 추가 내용 (erd E1 detail). 예: STATUS_CHANGED {"from":"TODO","to":"IN_PROGRESS"}. 없으면 null */
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> detail;

    /** 추가 내용이 있는 기록을 만듭니다. 예: 담당자별 상태 변경(F8) */
    public ActivityLog(Long teamId, ActivityCategory category, ActivityEventType eventType,
                       Long actorUserId, Long onBehalfOfUserId, Long taskId, String taskTitle,
                       Map<String, String> detail, LocalDateTime createdAt) {
        this.teamId = teamId;
        this.category = category;
        this.eventType = eventType;
        this.actorUserId = actorUserId;
        this.onBehalfOfUserId = onBehalfOfUserId;
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.detail = detail;
        this.createdAt = createdAt;
    }
}
