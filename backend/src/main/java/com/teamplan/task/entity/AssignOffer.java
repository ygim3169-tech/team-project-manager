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
 * 팀장의 배정 제안 (erd C3 assign_offer, F6-5).
 * 응답 기한은 만든 시각 + 24시간입니다.
 */
@Entity
@Table(name = "assign_offer")
@Getter
@NoArgsConstructor
public class AssignOffer {

    public static final int EXPIRE_HOURS = 24;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long taskId;
    private Long userId;
    private Long offeredBy;
    @Enumerated(EnumType.STRING)
    private AssignOfferStatus status;
    private LocalDateTime expiresAt;
    private LocalDateTime respondedAt;
    private LocalDateTime createdAt;

    /** 제안을 만듭니다. 처음 상태는 PENDING입니다. */
    public AssignOffer(Long taskId, Long userId, Long offeredBy, LocalDateTime createdAt) {
        this.taskId = taskId;
        this.userId = userId;
        this.offeredBy = offeredBy;
        this.status = AssignOfferStatus.PENDING;
        this.createdAt = createdAt;
        this.expiresAt = createdAt.plusHours(EXPIRE_HOURS);
    }

    /** 대기 중이고 24시간 기한 안인지 */
    public boolean isPendingAt(LocalDateTime now) {
        return status == AssignOfferStatus.PENDING && now.isBefore(expiresAt);
    }

    public void accept(LocalDateTime respondedAt) {
        this.status = AssignOfferStatus.ACCEPTED;
        this.respondedAt = respondedAt;
    }

    public void reject(LocalDateTime respondedAt) {
        this.status = AssignOfferStatus.REJECTED;
        this.respondedAt = respondedAt;
    }

    /** 업무 삭제로 취소합니다. */
    public void cancel() {
        this.status = AssignOfferStatus.CANCELLED;
    }
}
