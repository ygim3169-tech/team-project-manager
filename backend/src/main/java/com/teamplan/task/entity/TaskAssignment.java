package com.teamplan.task.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 담당 배정과 담당자별 상태 (erd C2 task_assignment).
 * endedAt이 null이면 지금 담당 중입니다.
 */
@Entity
@Table(name = "task_assignment")
@Getter
@NoArgsConstructor
public class TaskAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long taskId;
    private Long userId;
    @Enumerated(EnumType.STRING)
    private TaskStatus status;
    @Enumerated(EnumType.STRING)
    private AssignmentSource source;
    private LocalDateTime assignedAt;
    private LocalDateTime statusChangedAt;
    private LocalDateTime endedAt;

    /** 낙관적 잠금 번호 (erd 0-2, C2 task_assignment.version). 동시에 바꾸면 늦은 쪽이 409입니다 */
    @Version
    private int version;

    /** 담당을 맡습니다. 처음 상태는 할 일(TODO)입니다. */
    public TaskAssignment(Long taskId, Long userId, AssignmentSource source, LocalDateTime assignedAt) {
        this.taskId = taskId;
        this.userId = userId;
        this.status = TaskStatus.TODO;
        this.source = source;
        this.assignedAt = assignedAt;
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

    /** 담당을 끝낸 이유 (erd C2 end_reason). 담당 중이면 null입니다. */
    @Enumerated(EnumType.STRING)
    private AssignmentEndReason endReason;

    /** 담당을 끝냅니다. 행은 지우지 않고 끝낸 시각과 이유만 채웁니다(erd C2). */
    public void end(AssignmentEndReason reason, LocalDateTime endedAt) {
        this.endReason = reason;
        this.endedAt = endedAt;
    }
}
