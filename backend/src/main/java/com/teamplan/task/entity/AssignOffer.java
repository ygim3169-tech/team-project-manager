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

    /** 대기 중이고 24시간 기한 안인지. 받은 사람이 수락·거절할 수 있는지에 쓰입니다. */
    public boolean isPendingAt(LocalDateTime now) {
        return status == AssignOfferStatus.PENDING && now.isBefore(expiresAt);
    }

    /**
     * 상태가 PENDING인지 (기한과 관계없이).
     * 24시간이 지나도 퇴출 예약 작업(L9) 전까지는 PENDING으로 남고, DB의 "대기 중 1개" 제약도 상태로만 셉니다.
     * 그래서 중복 제안 검사와 업무 삭제 시 취소는 이 값으로 판단합니다(사용자 결정 2026-12-29).
     */
    public boolean isPending() {
        return status == AssignOfferStatus.PENDING;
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
