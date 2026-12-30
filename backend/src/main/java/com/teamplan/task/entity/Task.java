package com.teamplan.task.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 업무 (erd C1 task).
 * status와 unassigned는 담당 배정에서 계산한 값이라 직접 바꾸지 않습니다.
 */
@Entity
@Table(name = "task")
@Getter
@NoArgsConstructor
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long teamId;
    private String title;
    private String description;
    private LocalDate dueDate;
    @Enumerated(EnumType.STRING)
    private TaskStatus status;
    private boolean unassigned;
    private Long createdBy;
    private LocalDateTime deletedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 새 업무를 만듭니다(F6-1). 처음에는 할 일(TODO)이고 담당자 없는 업무입니다.
     * 마감일과 설명이 없으면 null을 넘깁니다.
     */
    public Task(Long teamId, String title, String description, LocalDate dueDate,
                Long createdBy, LocalDateTime createdAt) {
        this.teamId = teamId;
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.status = TaskStatus.TODO;
        this.unassigned = true;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    /** 담당 배정에서 계산한 업무 상태를 넣습니다(F8). TaskStatusCalculator만 부릅니다. */
    public void applyAssignmentState(TaskStatus status, boolean unassigned, LocalDateTime updatedAt) {
        this.status = status;
        this.unassigned = unassigned;
        this.updatedAt = updatedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * 낙관적 잠금 번호 (erd 0-2, C1 task.version). JPA가 이 행을 바꿀 때마다 1씩 올리고,
     * 그 사이 다른 요청이 먼저 바꿨으면 저장을 막습니다 → 409 (사용자 결정 2026-12-29, 코드 리뷰 R2).
     * 내용 수정뿐 아니라 상태 재계산·삭제로도 올라갑니다. E-3은 이 값을 받아 비교합니다.
     */
    @Version
    private int version;

    /** 업무 내용을 고칩니다(F6-2). 검증은 Service가 끝낸 뒤 부릅니다. */
    public void updateContent(String title, String description, LocalDate dueDate, LocalDateTime updatedAt) {
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.updatedAt = updatedAt;
    }

    /** 업무를 삭제 표시합니다(F6-3, 소프트 삭제). 행은 지우지 않습니다. */
    public void markDeleted(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
        this.updatedAt = deletedAt;
    }
}
