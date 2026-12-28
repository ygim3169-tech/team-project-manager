package com.teamplan.team.entity;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 팀 (erd B1 team). 팀장인지는 leaderUserId로만 판단합니다.
 */
@Getter
@NoArgsConstructor
public class Team {

    private Long id;
    private String name;
    private int capacity;
    private Long leaderUserId;
    private Long createdBy;
    private LocalDateTime deletedAt;
    private LocalDateTime createdAt;

    public Team(String name, int capacity, Long leaderUserId, Long createdBy, LocalDateTime createdAt) {
        this.name = name;
        this.capacity = capacity;
        this.leaderUserId = leaderUserId;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    /** 저장소가 저장할 때 새 ID를 붙입니다. 다른 곳에서는 부르지 않습니다. */
    public void assignId(Long id) {
        this.id = id;
    }

    /** 팀을 삭제 상태로 표시합니다(소프트 삭제). */
    public void markDeleted(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean isLeader(Long userId) {
        return leaderUserId != null && leaderUserId.equals(userId);
    }
}
