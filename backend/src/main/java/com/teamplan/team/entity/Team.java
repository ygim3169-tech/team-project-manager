package com.teamplan.team.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 팀 (erd B1 team). 팀장인지는 leaderUserId로만 판단합니다.
 */
@Entity
@Table(name = "team")
@Getter
@NoArgsConstructor
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    /** DB 열은 TINYINT입니다(erd B1). */
    @JdbcTypeCode(SqlTypes.TINYINT)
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
