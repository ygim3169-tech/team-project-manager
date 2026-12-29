package com.teamplan.task.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 담당 요청 (erd C4 assign_request, F7).
 * 요청 기한은 요청 시각 + 12시간입니다.
 */
@Entity
@Table(name = "assign_request")
@Getter
@NoArgsConstructor
public class AssignRequest {

    public static final int EXPIRE_HOURS = 12;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long taskId;
    private Long requesterId;
    @Enumerated(EnumType.STRING)
    private AssignRequestStatus status;
    private LocalDateTime requestedAt;
    private LocalDateTime expiresAt;
    private String rejectReason;
    private Long handledBy;
    private LocalDateTime handledAt;

    /** 담당을 요청합니다(F7-1). 처음 상태는 PENDING입니다. */
    public AssignRequest(Long taskId, Long requesterId, LocalDateTime requestedAt) {
        this.taskId = taskId;
        this.requesterId = requesterId;
        this.status = AssignRequestStatus.PENDING;
        this.requestedAt = requestedAt;
        this.expiresAt = requestedAt.plusHours(EXPIRE_HOURS);
    }

    /** 대기 중이고 12시간 기한 안인지 */
    public boolean isPendingAt(LocalDateTime now) {
        return status == AssignRequestStatus.PENDING && now.isBefore(expiresAt);
    }

    /** 팀장이 승인합니다(F7-3). */
    public void approve(Long leaderId, LocalDateTime handledAt) {
        this.status = AssignRequestStatus.APPROVED;
        this.handledBy = leaderId;
        this.handledAt = handledAt;
    }

    /** 팀장이 거절합니다(F7-3). 사유가 없으면 null입니다. */
    public void reject(Long leaderId, String rejectReason, LocalDateTime handledAt) {
        this.status = AssignRequestStatus.REJECTED;
        this.rejectReason = rejectReason;
        this.handledBy = leaderId;
        this.handledAt = handledAt;
    }

    /** 요청을 취소합니다(요청자 취소, 업무 삭제). */
    public void cancel() {
        this.status = AssignRequestStatus.CANCELLED;
    }
}
