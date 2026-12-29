package com.teamplan.task.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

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

    /**
     * 담당 배정에서 계산한 업무 상태를 넣습니다(F8).
     * 지금은 가상 데이터만 씁니다. 담당 기능 단계에서 상태 계산 처리가 이 메서드를 부릅니다.
     */
    public void applyAssignmentState(TaskStatus status, boolean unassigned, LocalDateTime updatedAt) {
        this.status = status;
        this.unassigned = unassigned;
        this.updatedAt = updatedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /** 수정 충돌 확인용 번호 (erd C1 task.version). 내용을 고칠 때마다 1씩 늘어납니다(api-spec E-3). */
    private int version;

    /** 업무 내용을 고칩니다(F6-2). 검증은 Service가 끝낸 뒤 부릅니다. */
    public void updateContent(String title, String description, LocalDate dueDate, LocalDateTime updatedAt) {
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.updatedAt = updatedAt;
        this.version = this.version + 1;
    }

    /** 업무를 삭제 표시합니다(F6-3, 소프트 삭제). 행은 지우지 않습니다. */
    public void markDeleted(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
        this.updatedAt = deletedAt;
    }
}
